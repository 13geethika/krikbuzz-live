package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.dto.BallResponse;
import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageResponse;
import com.krikbuzz.live.modules.matches.dto.InningsResponse;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.matches.dto.MatchScoreUpdate;
import com.krikbuzz.live.modules.predictions.dto.PredictionResponse;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class MatchEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;
    private final CricketScoringService scoringService;

    public MatchEventPublisher(
            ApplicationEventPublisher applicationEventPublisher,
            CricketScoringService scoringService
    ) {
        this.applicationEventPublisher = applicationEventPublisher;
        this.scoringService = scoringService;
    }

    public void publishDelivery(Match match, BallDelivery delivery) {
        publish(MatchEventType.DELIVERY, match, delivery, null);
    }

    public void publishInningsCompleted(Match match, BallDelivery delivery, MatchInnings innings) {
        publish(MatchEventType.INNINGS_COMPLETED, match, delivery, toInningsResponse(innings));
    }

    public void publishMatchCompleted(Match match, BallDelivery delivery, MatchInnings innings) {
        publish(MatchEventType.MATCH_COMPLETED, match, delivery, toInningsResponse(innings));
    }

    public void publishCycleStarted(Match match) {
        applicationEventPublisher.publishEvent(new MatchEventMessage(
                MatchEventType.CYCLE_STARTED,
                match.getId(),
                match.getLastDeliverySeq(),
                null,
                toScoreUpdate(match),
                null,
                null
        ));
    }

    public void publishCommentary(CommentaryResponse commentary) {
        applicationEventPublisher.publishEvent(new MatchEventMessage(
                MatchEventType.COMMENTARY,
                commentary.matchId(),
                commentary.deliverySeq(),
                null,
                null,
                null,
                commentary
        ));
    }

    public void publishPredictionResolved(String matchId, long deliverySeq, PredictionResponse prediction) {
        applicationEventPublisher.publishEvent(new MatchEventMessage(
                MatchEventType.PREDICTION_RESOLVED,
                matchId,
                deliverySeq,
                null,
                null,
                null,
                null,
                prediction
        ));
    }

    public void publishDiscussionMessage(DiscussionMessageResponse message) {
        applicationEventPublisher.publishEvent(new MatchEventMessage(
                MatchEventType.DISCUSSION_MESSAGE,
                message.matchId(),
                0,
                null,
                null,
                null,
                null,
                null,
                message
        ));
    }

    private void publish(
            MatchEventType type,
            Match match,
            BallDelivery delivery,
            InningsResponse completedInnings
    ) {
        applicationEventPublisher.publishEvent(new MatchEventMessage(
                type,
                match.getId(),
                delivery.getSeq(),
                toBallResponse(delivery),
                toScoreUpdate(match),
                completedInnings,
                null
        ));
    }

    public BallResponse toBallResponse(BallDelivery delivery) {
        return new BallResponse(
                delivery.getSeq(),
                delivery.getCycleNumber(),
                delivery.getInnings(),
                delivery.getOverNumber(),
                delivery.getBallNumber(),
                delivery.getBatsman(),
                delivery.getBowler(),
                delivery.getRuns(),
                delivery.getExtras(),
                delivery.getExtraType().name(),
                delivery.getTotalRuns(),
                delivery.isWicket(),
                delivery.getWicketType(),
                delivery.isLegalDelivery()
        );
    }

    private MatchScoreUpdate toScoreUpdate(Match match) {
        return new MatchScoreUpdate(
                match.getMatchName(),
                match.getTeam1(),
                match.getTeam2(),
                match.getStatus().name(),
                match.getCurrentInnings(),
                match.getCurrentCycle(),
                match.getTotalRuns(),
                match.getWickets(),
                match.getLegalBalls(),
                scoringService.formatOvers(match.getLegalBalls()),
                scoringService.calculateRunRate(match.getTotalRuns(), match.getLegalBalls()),
                match.getOversLimit(),
                match.getTargetRuns(),
                match.getResult(),
                match.getLastDeliverySeq()
        );
    }

    private InningsResponse toInningsResponse(MatchInnings innings) {
        return new InningsResponse(
                innings.getCycleNumber(),
                innings.getInningsNumber(),
                innings.getBattingTeam(),
                innings.getBowlingTeam(),
                innings.getTotalRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                scoringService.formatOvers(innings.getLegalBalls()),
                innings.getTargetRuns(),
                innings.isCompleted(),
                innings.getResult()
        );
    }
}
