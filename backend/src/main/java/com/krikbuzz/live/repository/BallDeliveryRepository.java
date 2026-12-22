package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.BallDelivery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallDeliveryRepository extends JpaRepository<BallDelivery, Long> {

    Optional<BallDelivery> findTopByMatch_IdOrderBySeqDesc(String matchId);

    Optional<BallDelivery> findTopByMatch_IdAndInningsOrderBySeqDesc(String matchId, int innings);

    Optional<BallDelivery> findTopByMatch_IdAndCycleNumberAndInningsOrderBySeqDesc(
            String matchId,
            int cycleNumber,
            int innings
    );

    List<BallDelivery> findTop10ByMatch_IdOrderBySeqDesc(String matchId);

    List<BallDelivery> findTop10ByMatch_IdAndCycleNumberOrderBySeqDesc(String matchId, int cycleNumber);

    Optional<BallDelivery> findByMatch_IdAndSeq(String matchId, long seq);

    List<BallDelivery> findByMatch_IdAndInningsAndOverNumberOrderBySeqAsc(
            String matchId,
            int innings,
            int overNumber
    );

    List<BallDelivery> findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
            String matchId,
            int cycleNumber,
            int innings,
            int overNumber
    );

    List<BallDelivery> findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
            String matchId,
            long seq,
            Pageable pageable
    );
}
