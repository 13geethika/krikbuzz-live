package com.krikbuzz.live.modules.askmatch.service;

import com.krikbuzz.live.modules.matches.service.CricketScoringService;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.exception.MatchNotFoundException;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

@Service
public class PersistedAskMatchContextLoader implements AskMatchContextLoader {

    private static final int WICKETS_PER_INNINGS = 10;

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final CricketScoringService scoringService;

    public PersistedAskMatchContextLoader(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository,
            BallDeliveryRepository deliveryRepository,
            CricketScoringService scoringService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.deliveryRepository = deliveryRepository;
        this.scoringService = scoringService;
    }

    @Override
    @Transactional(readOnly = true)
    public AskMatchContext load(String matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));

        int cycle = match.getCurrentCycle();
        String battingTeam = match.getCurrentInnings() % 2 == 1 ? match.getTeam1() : match.getTeam2();
        String bowlingTeam = match.getCurrentInnings() % 2 == 1 ? match.getTeam2() : match.getTeam1();
        List<MatchInnings> matchInnings = inningsRepository
                .findByMatch_IdAndCycleNumberOrderByInningsNumberAsc(matchId, cycle);
        MatchInnings currentInnings = matchInnings.stream()
                .filter(innings -> innings.getInningsNumber() == match.getCurrentInnings())
                .findFirst()
                .orElse(null);
        if (currentInnings != null) {
            battingTeam = currentInnings.getBattingTeam();
            bowlingTeam = currentInnings.getBowlingTeam();
        }

        int ballsRemaining = Math.max(0, match.getOversLimit() * 6 - match.getLegalBalls());
        Integer runsRequired = match.getTargetRuns() == null
                ? null
                : Math.max(0, match.getTargetRuns() - match.getTotalRuns());
        BigDecimal requiredRunRate = calculateRequiredRunRate(match, runsRequired, ballsRemaining);
        List<AskMatchContext.InningsFact> inningsFacts = matchInnings.stream()
                .map(innings -> new AskMatchContext.InningsFact(
                        innings.getInningsNumber(),
                        innings.getBattingTeam(),
                        innings.getTotalRuns(),
                        innings.getWickets(),
                        scoringService.formatOvers(innings.getLegalBalls()),
                        innings.isCompleted(),
                        innings.getResult()
                ))
                .toList();
        List<AskMatchContext.DeliveryFact> recentDeliveries = deliveryRepository
                .findTop10ByMatch_IdAndCycleNumberOrderBySeqDesc(matchId, cycle).stream()
                .sorted(Comparator.comparingLong(BallDelivery::getSeq))
                .map(this::toDeliveryFact)
                .toList();
        List<AskMatchContext.BatterScoreFact> batterScores = deliveryRepository
                .summarizeBatsmanRuns(matchId, cycle).stream()
                .map(row -> new AskMatchContext.BatterScoreFact(
                        row.getInnings(),
                        row.getBatsman(),
                        row.getBatRuns()
                ))
                .toList();

        return new AskMatchContext(
                match.getMatchName(),
                match.getStatus().name(),
                match.getResult(),
                cycle,
                match.getCurrentInnings(),
                battingTeam,
                bowlingTeam,
                match.getTotalRuns(),
                match.getWickets(),
                Math.max(0, WICKETS_PER_INNINGS - match.getWickets()),
                match.getLegalBalls(),
                scoringService.formatOvers(match.getLegalBalls()),
                match.getOversLimit(),
                scoringService.calculateRunRate(match.getTotalRuns(), match.getLegalBalls()),
                match.getTargetRuns(),
                runsRequired,
                ballsRemaining,
                scoringService.formatOvers(ballsRemaining),
                requiredRunRate,
                inningsFacts,
                recentDeliveries,
                batterScores
        );
    }

    private BigDecimal calculateRequiredRunRate(Match match, Integer runsRequired, int ballsRemaining) {
        if (match.getStatus() != MatchStatus.LIVE || runsRequired == null) {
            return null;
        }
        if (runsRequired == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        if (ballsRemaining == 0) {
            return null;
        }
        return BigDecimal.valueOf(runsRequired)
                .multiply(BigDecimal.valueOf(6))
                .divide(BigDecimal.valueOf(ballsRemaining), 2, RoundingMode.HALF_UP);
    }

    private AskMatchContext.DeliveryFact toDeliveryFact(BallDelivery delivery) {
        return new AskMatchContext.DeliveryFact(
                delivery.getSeq(),
                delivery.getInnings(),
                delivery.getOverNumber(),
                delivery.getBallNumber(),
                delivery.getBatsman(),
                delivery.getBowler(),
                delivery.getRuns(),
                delivery.getExtras(),
                delivery.getTotalRuns(),
                delivery.isWicket()
        );
    }
}
