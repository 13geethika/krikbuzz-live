package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.predictions.service.PredictionResolutionService;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.exception.MatchNotFoundException;
import com.krikbuzz.live.modules.matches.exception.MatchSimulationConflictException;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class MatchSimulationService {

    private static final int WICKETS_PER_INNINGS = 10;

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository ballDeliveryRepository;
    private final MatchInningsRepository inningsRepository;
    private final CricketScoringService scoringService;
    private final DemoDeliveryGenerator deliveryGenerator;
    private final DemoPlayerRotationService playerRotationService;
    private final MatchEventPublisher matchEventPublisher;
    private final PredictionResolutionService predictionResolutionService;
    private final DemoMatchService demoMatchService;
    private final String demoMatchId;

    public MatchSimulationService(
            MatchRepository matchRepository,
            BallDeliveryRepository ballDeliveryRepository,
            MatchInningsRepository inningsRepository,
            CricketScoringService scoringService,
            DemoDeliveryGenerator deliveryGenerator,
            DemoPlayerRotationService playerRotationService,
            MatchEventPublisher matchEventPublisher,
            PredictionResolutionService predictionResolutionService,
            DemoMatchService demoMatchService,
            @Value("${app.demo.match-id:demo}") String demoMatchId
    ) {
        this.matchRepository = matchRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
        this.inningsRepository = inningsRepository;
        this.scoringService = scoringService;
        this.deliveryGenerator = deliveryGenerator;
        this.playerRotationService = playerRotationService;
        this.matchEventPublisher = matchEventPublisher;
        this.predictionResolutionService = predictionResolutionService;
        this.demoMatchService = demoMatchService;
        this.demoMatchId = demoMatchId;
    }

    @Transactional
    public synchronized Optional<BallDelivery> simulateNextDemoDelivery() {
        return simulateNextDeliveryInternal(demoMatchId, false);
    }

    @Transactional
    public synchronized BallDelivery simulateNextDelivery(String matchId) {
        return simulateNextDeliveryInternal(matchId, true)
                .orElseThrow(() -> new MatchSimulationConflictException(
                        "Cannot simulate a delivery for a non-live match."
                ));
    }

    private Optional<BallDelivery> simulateNextDeliveryInternal(String matchId, boolean strict) {
        Match match = findMatchForUpdate(matchId);
        if (match.getStatus() != MatchStatus.LIVE) {
            if (strict) {
                throw new MatchSimulationConflictException(
                        "Match '" + matchId + "' is " + match.getStatus() + " and cannot be simulated."
                );
            }
            return Optional.empty();
        }

        ensureCurrentInnings(match);
        playerRotationService.ensureCurrentBowler(match);
        DeliveryOutcome outcome = deliveryGenerator.generate();
        return Optional.of(persistDelivery(
                match,
                match.getStriker(),
                match.getCurrentBowler(),
                outcome
        ));
    }

    @Transactional
    public synchronized BallDelivery recordDelivery(
            String matchId,
            String batsman,
            String bowler,
            DeliveryOutcome outcome
    ) {
        Match match = findMatchForUpdate(matchId);
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new IllegalStateException("Cannot record a delivery for a non-live match.");
        }
        ensureCurrentInnings(match);
        return persistDelivery(match, batsman, bowler, outcome);
    }

    private BallDelivery persistDelivery(
            Match match,
            String batsman,
            String bowler,
            DeliveryOutcome outcome
    ) {
        long sequence = match.getLastDeliverySeq() + 1;
        BallDelivery delivery = new BallDelivery(
                match,
                sequence,
                match.getCurrentCycle(),
                match.getCurrentInnings(),
                match.getLegalBalls() / 6,
                match.getLegalBalls() % 6 + 1,
                batsman,
                bowler,
                outcome.runs(),
                outcome.extras(),
                outcome.extraType(),
                outcome.wicket(),
                outcome.wicketType()
        );

        scoringService.applyDelivery(match, delivery);
        match.setLastDeliverySeq(sequence);
        playerRotationService.applyDelivery(match, delivery);
        ballDeliveryRepository.save(delivery);
        matchRepository.save(match);
        matchEventPublisher.publishDelivery(match, delivery);
        boolean legalOverCompleted = delivery.isLegalDelivery() && match.getLegalBalls() % 6 == 0;
        LifecycleResult lifecycle = updateInningsAndLifecycle(match, delivery);
        matchRepository.save(match);
        if (lifecycle.completedInnings() != null && !lifecycle.cycleStarted()) {
            matchEventPublisher.publishInningsCompleted(match, delivery, lifecycle.completedInnings());
            if (lifecycle.matchCompleted()) {
                matchEventPublisher.publishMatchCompleted(match, delivery, lifecycle.completedInnings());
            }
        }
        predictionResolutionService.resolveIfComplete(
                match.getId(),
                delivery.getCycleNumber(),
                delivery.getInnings(),
                delivery.getOverNumber(),
                delivery.getSeq(),
                lifecycle.completedInnings() != null,
                legalOverCompleted
        );
        return delivery;
    }

    private LifecycleResult updateInningsAndLifecycle(Match match, BallDelivery delivery) {
        MatchInnings innings = ensureCurrentInnings(match);
        innings.setTotalRuns(match.getTotalRuns());
        innings.setWickets(match.getWickets());
        innings.setLegalBalls(match.getLegalBalls());

        boolean chaseCompleted = match.getCurrentInnings() == 2
                && match.getTargetRuns() != null
                && match.getTotalRuns() >= match.getTargetRuns();
        boolean inningsCompleted = match.getWickets() >= WICKETS_PER_INNINGS
                || match.getLegalBalls() >= match.getOversLimit() * 6
                || chaseCompleted;

        if (!inningsCompleted) {
            return new LifecycleResult(null, false);
        }
        innings.setCompleted(true);

        if (chaseCompleted || match.getCurrentInnings() >= match.getInningsLimit()) {
            completeMatch(match, innings);
            inningsRepository.save(innings);
            if (match.getId().equals(demoMatchId)) {
                matchRepository.save(match);
                matchEventPublisher.publishInningsCompleted(match, delivery, innings);
                matchEventPublisher.publishMatchCompleted(match, delivery, innings);
                demoMatchService.startNextCycle(match);
                matchEventPublisher.publishCycleStarted(match);
                return new LifecycleResult(innings, true, true);
            }
            return new LifecycleResult(innings, true);
        }

        int firstInningsRuns = match.getTotalRuns();
        match.setCurrentInnings(match.getCurrentInnings() + 1);
        match.setTargetRuns(firstInningsRuns + 1);
        match.setTotalRuns(0);
        match.setWickets(0);
        match.setLegalBalls(0);
        MatchInnings nextInnings = playerRotationService.initializeInnings(match);
        inningsRepository.save(nextInnings);
        return new LifecycleResult(innings, false);
    }

    private void completeMatch(Match match, MatchInnings finalInnings) {
        match.setStatus(MatchStatus.COMPLETED);
        int firstInningsRuns = inningsRepository
                .findByMatch_IdAndCycleNumberAndInningsNumber(
                        match.getId(), match.getCurrentCycle(), 1
                )
                .map(MatchInnings::getTotalRuns)
                .orElse(0);
        if (match.getCurrentInnings() == 1) {
            match.setResult(match.getTotalRuns() == 0 ? "Match completed" : "Innings completed");
        } else if (match.getTotalRuns() == firstInningsRuns) {
            match.setResult("Match tied");
        } else if (match.getTotalRuns() > firstInningsRuns) {
            match.setResult(finalInnings.getBattingTeam() + " won by "
                    + (WICKETS_PER_INNINGS - match.getWickets()) + " wickets");
        } else {
            match.setResult(finalInnings.getBowlingTeam() + " won by "
                    + (firstInningsRuns - match.getTotalRuns()) + " runs");
        }
        finalInnings.setResult(match.getResult());
    }

    private MatchInnings ensureCurrentInnings(Match match) {
        return inningsRepository.findByMatch_IdAndCycleNumberAndInningsNumber(
                        match.getId(), match.getCurrentCycle(), match.getCurrentInnings()
                )
                .orElseGet(() -> {
                    MatchInnings innings = playerRotationService.initializeInnings(match);
                    return inningsRepository.save(innings);
                });
    }

    private Match findMatchForUpdate(String matchId) {
        return matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));
    }

    private record LifecycleResult(
            MatchInnings completedInnings,
            boolean matchCompleted,
            boolean cycleStarted
    ) {
        private LifecycleResult(MatchInnings completedInnings, boolean matchCompleted) {
            this(completedInnings, matchCompleted, false);
        }
    }
}
