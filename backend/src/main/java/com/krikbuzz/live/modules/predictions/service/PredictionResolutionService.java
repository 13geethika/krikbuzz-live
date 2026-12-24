package com.krikbuzz.live.modules.predictions.service;

import com.krikbuzz.live.modules.matches.service.MatchEventPublisher;
import com.krikbuzz.live.modules.predictions.dto.PredictionResponse;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.predictions.entity.MatchLeaderboardEntry;
import com.krikbuzz.live.modules.predictions.entity.MatchPrediction;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchLeaderboardRepository;
import com.krikbuzz.live.modules.predictions.repository.MatchPredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class PredictionResolutionService {

    private static final int EXACT_RUNS_POINTS = 10;
    private static final int ADJACENT_RUNS_POINTS = 3;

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
            int cycleNumber,
            int innings,
            int overNumber,
            long deliverySeq,
            boolean inningsCompleted,
            boolean legalOverCompleted
    ) {
        List<BallDelivery> deliveries = deliveryRepository
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                        matchId, cycleNumber, innings, overNumber
                );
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
                cycleNumber,
                innings,
                overNumber
        );
        Instant resolvedAt = Instant.now();
        for (MatchPrediction prediction : predictions) {
            int actualRunBucket = runBucket(actualRuns);
            int bucketDistance = Math.abs(prediction.getPredictedRunBucket() - actualRunBucket);
            boolean exactRuns = bucketDistance == 0;
            boolean exactWicket = prediction.isPredictedWicket() == actualWicket;
            int points = exactRuns ? EXACT_RUNS_POINTS
                    : bucketDistance == 1 ? ADJACENT_RUNS_POINTS : 0;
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
                prediction.getCycleNumber(),
                prediction.getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getPredictedRunBucket(),
                prediction.isPredictedWicket(),
                prediction.getActualRuns(),
                prediction.getActualRuns() == null ? null : runBucket(prediction.getActualRuns()),
                prediction.getActualWicket(),
                prediction.getPointsAwarded(),
                prediction.isResolved(),
                prediction.getCreatedAt(),
                prediction.getResolvedAt()
        );
    }

    private int runBucket(int runs) {
        return runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
    }
}
