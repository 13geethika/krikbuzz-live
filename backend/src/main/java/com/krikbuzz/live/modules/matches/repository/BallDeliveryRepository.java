package com.krikbuzz.live.modules.matches.repository;

import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query("""
            SELECT d.innings AS innings, d.batsman AS batsman, SUM(d.runs) AS batRuns
            FROM BallDelivery d
            WHERE d.match.id = :matchId AND d.cycleNumber = :cycleNumber
            GROUP BY d.innings, d.batsman
            ORDER BY d.innings ASC, SUM(d.runs) DESC, d.batsman ASC
            """)
    List<BatsmanRunsProjection> summarizeBatsmanRuns(
            @Param("matchId") String matchId,
            @Param("cycleNumber") int cycleNumber
    );

    interface BatsmanRunsProjection {
        int getInnings();

        String getBatsman();

        long getBatRuns();
    }
}
