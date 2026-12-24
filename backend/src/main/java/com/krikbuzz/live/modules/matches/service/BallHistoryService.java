package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.dto.BallHistoryResponse;
import com.krikbuzz.live.modules.matches.dto.BallResponse;
import com.krikbuzz.live.modules.matches.exception.MatchNotFoundException;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class BallHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MatchRepository matchRepository;
    private final BallDeliveryRepository ballDeliveryRepository;

    public BallHistoryService(
            MatchRepository matchRepository,
            BallDeliveryRepository ballDeliveryRepository
    ) {
        this.matchRepository = matchRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
    }

    @Transactional(readOnly = true)
    public BallHistoryResponse getBalls(String matchId, long cursor, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new MatchNotFoundException(matchId);
        }
        if (cursor < 0) {
            throw new IllegalArgumentException("Ball history cursor cannot be negative.");
        }
        if (limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Ball history limit must be between 1 and 100.");
        }

        List<com.krikbuzz.live.modules.matches.entity.BallDelivery> deliveries = new ArrayList<>(
                ballDeliveryRepository.findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                        matchId,
                        cursor,
                        PageRequest.of(0, limit + 1)
                )
        );
        boolean hasMore = deliveries.size() > limit;
        if (hasMore) {
            deliveries.remove(deliveries.size() - 1);
        }
        List<BallResponse> balls = deliveries.stream()
                .map(delivery -> new BallResponse(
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
                ))
                .toList();
        long nextCursor = balls.isEmpty() ? cursor : balls.get(balls.size() - 1).seq();
        return new BallHistoryResponse(balls, nextCursor, hasMore);
    }
}
