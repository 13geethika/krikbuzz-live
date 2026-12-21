package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.BallDelivery;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.exception.MatchNotFoundException;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchSimulationService {

    private static final int WICKETS_PER_INNINGS = 10;

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository ballDeliveryRepository;
    private final CricketScoringService scoringService;
    private final DemoDeliveryGenerator deliveryGenerator;

    public MatchSimulationService(
            MatchRepository matchRepository,
            BallDeliveryRepository ballDeliveryRepository,
            CricketScoringService scoringService,
            DemoDeliveryGenerator deliveryGenerator
    ) {
        this.matchRepository = matchRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
        this.scoringService = scoringService;
        this.deliveryGenerator = deliveryGenerator;
    }

    @Transactional
    public synchronized BallDelivery simulateNextDemoDelivery() {
        Match match = findMatch(DemoMatchService.DEMO_MATCH_ID);
        prepareNextInningsIfRequired(match);
        long sequence = nextSequence(match.getId());
        GeneratedDelivery generated = deliveryGenerator.generate(match, sequence);
        return persistDelivery(match, sequence, generated.batsman(), generated.bowler(), generated.outcome());
    }

    @Transactional
    public synchronized BallDelivery recordDelivery(
            String matchId,
            String batsman,
            String bowler,
            DeliveryOutcome outcome
    ) {
        Match match = findMatch(matchId);
        if (match.getWickets() >= WICKETS_PER_INNINGS) {
            prepareNextInningsIfRequired(match);
        }
        return persistDelivery(match, nextSequence(matchId), batsman, bowler, outcome);
    }

    private BallDelivery persistDelivery(
            Match match,
            long sequence,
            String batsman,
            String bowler,
            DeliveryOutcome outcome
    ) {
        int legalBallsBeforeDelivery = match.getLegalBalls();
        BallDelivery delivery = new BallDelivery(
                match,
                sequence,
                match.getCurrentInnings(),
                legalBallsBeforeDelivery / 6,
                legalBallsBeforeDelivery % 6 + 1,
                batsman,
                bowler,
                outcome.runs(),
                outcome.extras(),
                outcome.extraType(),
                outcome.wicket(),
                outcome.wicketType()
        );

        scoringService.applyDelivery(match, delivery);
        ballDeliveryRepository.save(delivery);
        matchRepository.save(match);
        return delivery;
    }

    private void prepareNextInningsIfRequired(Match match) {
        if (match.getWickets() >= WICKETS_PER_INNINGS) {
            match.setCurrentInnings(match.getCurrentInnings() + 1);
            match.setTotalRuns(0);
            match.setWickets(0);
            match.setLegalBalls(0);
        }
    }

    private long nextSequence(String matchId) {
        return ballDeliveryRepository.findTopByMatch_IdOrderBySeqDesc(matchId)
                .map(delivery -> delivery.getSeq() + 1)
                .orElse(1L);
    }

    private Match findMatch(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));
    }
}
