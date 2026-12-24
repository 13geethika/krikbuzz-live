package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.matches.service.CricketScoringService;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PersistedCommentaryContextLoader implements CommentaryContextLoader {

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository ballDeliveryRepository;
    private final MatchInningsRepository inningsRepository;
    private final CricketScoringService scoringService;

    public PersistedCommentaryContextLoader(
            MatchRepository matchRepository,
            BallDeliveryRepository ballDeliveryRepository,
            MatchInningsRepository inningsRepository,
            CricketScoringService scoringService
    ) {
        this.matchRepository = matchRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
        this.inningsRepository = inningsRepository;
        this.scoringService = scoringService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CommentaryContext> load(MatchEventMessage event) {
        Optional<Match> matchResult = matchRepository.findById(event.matchId());
        Optional<BallDelivery> deliveryResult = ballDeliveryRepository
                .findByMatch_IdAndSeq(event.matchId(), event.seq());
        if (matchResult.isEmpty() || deliveryResult.isEmpty()) {
            return Optional.empty();
        }

        Match match = matchResult.get();
        BallDelivery delivery = deliveryResult.get();
        CommentaryEventType eventType = resolveEventType(event.type(), delivery);
        if (eventType == null) {
            return Optional.empty();
        }

        Optional<MatchInnings> inningsResult = inningsRepository
                .findByMatch_IdAndCycleNumberAndInningsNumber(
                        event.matchId(), delivery.getCycleNumber(), delivery.getInnings()
                );
        if (inningsResult.isEmpty()) {
            return Optional.empty();
        }

        MatchInnings innings = inningsResult.get();
        boolean eventCycleCompleted = delivery.getCycleNumber() < match.getCurrentCycle()
                || event.type() == MatchEventType.MATCH_COMPLETED;
        return Optional.of(new CommentaryContext(
                match.getId(),
                match.getMatchName(),
                eventType,
                delivery.getSeq(),
                innings.getInningsNumber(),
                delivery.getOverNumber(),
                delivery.getBallNumber(),
                innings.getBattingTeam(),
                innings.getBowlingTeam(),
                delivery.getBatsman(),
                delivery.getBowler(),
                delivery.getRuns(),
                delivery.getExtras(),
                delivery.getExtraType().name(),
                delivery.getTotalRuns(),
                delivery.isWicket(),
                delivery.getWicketType(),
                innings.getTotalRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                scoringService.formatOvers(innings.getLegalBalls()),
                eventCycleCompleted ? "COMPLETED" : match.getStatus().name(),
                eventCycleCompleted ? innings.getResult() : match.getResult()
        ));
    }

    private CommentaryEventType resolveEventType(MatchEventType eventType, BallDelivery delivery) {
        if (eventType == MatchEventType.INNINGS_COMPLETED) {
            return CommentaryEventType.INNINGS_COMPLETED;
        }
        if (eventType == MatchEventType.MATCH_COMPLETED) {
            return CommentaryEventType.MATCH_COMPLETED;
        }
        if (eventType != MatchEventType.DELIVERY) {
            return null;
        }
        if (delivery.isWicket()) {
            return CommentaryEventType.WICKET;
        }
        return delivery.getRuns() >= 4 ? CommentaryEventType.BOUNDARY : CommentaryEventType.DELIVERY;
    }
}
