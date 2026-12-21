package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.BallHistoryResponse;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.exception.MatchNotFoundException;
import com.krikbuzz.live.repository.BallDeliveryRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BallHistoryService {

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
    public BallHistoryResponse getBalls(String matchId, long since) {
        if (!matchRepository.existsById(matchId)) {
            throw new MatchNotFoundException(matchId);
        }

        return new BallHistoryResponse(
                ballDeliveryRepository.findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(matchId, since)
                        .stream()
                        .map(delivery -> new BallResponse(
                                delivery.getSeq(),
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
                        .toList()
        );
    }
}
