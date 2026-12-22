package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.entity.BallDelivery;
import com.krikbuzz.live.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.entity.MatchPrediction;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.repository.MatchPredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class PredictionResolutionService {

    private static final int EXACT_RUNS_POINTS = 10;
    private static final int WICKET_RESULT_POINTS = 5;

    private final BallDeliveryRepository deliveryRepository;
    private final MatchPredictionRepository predictionRepository;
    private final MatchLeaderboardRepository leaderboardRepository;
    private final MatchEventPublisher eventPublisher;

    public PredictionResolutionService(
            BallDeliveryRepository deliveryRepository,
            MatchPredictionRepository predictionRepository,
            MatchLeaderboardRepository leaderboardRepository,
            MatchEventPublisher eventPublisher
    ) {
        this.deliveryRepository = deliveryRepository;
        this.predictionRepository = predictionRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void resolveIfComplete(
            String matchId,
            int innings,
            int overNumber,
            long deliverySeq,
            boolean inningsCompleted,
            boolean legalOverCompleted
    ) {
        List<BallDelivery> deliveries = deliveryRepository
                .findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(matchId, innings, overNumber);
        if (deliveries.isEmpty()) {
            return;
        }
        long legalDeliveries = deliveries.stream().filter(BallDelivery::isLegalDelivery).count();
        if (!inningsCompleted && (!legalOverCompleted || legalDeliveries < 6)) {
            return;
        }

        int actualRuns = deliveries.stream().mapToInt(BallDelivery::getTotalRuns).sum();
        boolean actualWicket = deliveries.stream().anyMatch(BallDelivery::isWicket);
        List<MatchPrediction> predictions = predictionRepository.findUnresolvedWindowForUpdate(
                matchId,
                innings,
                overNumber
        );
        Instant resolvedAt = Instant.now();
        for (MatchPrediction prediction : predictions) {
            boolean exactRuns = prediction.getPredictedRuns() == actualRuns;
            boolean exactWicket = prediction.isPredictedWicket() == actualWicket;
            int points = (exactRuns ? EXACT_RUNS_POINTS : 0)
                    + (exactWicket ? WICKET_RESULT_POINTS : 0);
            prediction.resolve(actualRuns, actualWicket, points, resolvedAt);

            MatchLeaderboardEntry entry = leaderboardRepository
                    .findByMatch_IdAndParticipant_ParticipantId(
                            matchId,
                            prediction.getParticipant().getParticipantId()
                    )
                    .orElseGet(() -> new MatchLeaderboardEntry(
                            prediction.getMatch(),
                            prediction.getParticipant()
                    ));
            entry.recordResolvedPrediction(points, exactRuns, exactWicket);
            leaderboardRepository.save(entry);
            eventPublisher.publishPredictionResolved(matchId, deliverySeq, toResponse(prediction));
        }
    }

    private PredictionResponse toResponse(MatchPrediction prediction) {
        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getId(),
                prediction.getParticipant().getParticipantId(),
                prediction.getParticipant().getDisplayName(),
                prediction.getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getPredictedRuns(),
                prediction.isPredictedWicket(),
                prediction.getActualRuns(),
                prediction.getActualWicket(),
                prediction.getPointsAwarded(),
                prediction.isResolved(),
                prediction.getCreatedAt(),
                prediction.getResolvedAt()
        );
    }
}
