package com.krikbuzz.live.modules.predictions.repository;

import com.krikbuzz.live.modules.predictions.entity.MatchPrediction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchPredictionRepository extends JpaRepository<MatchPrediction, Long> {

    Optional<MatchPrediction> findByMatch_IdAndParticipant_ParticipantIdAndCycleNumberAndInningsNumberAndOverNumber(
            String matchId,
            String participantId,
            int cycleNumber,
            int inningsNumber,
            int overNumber
    );

    List<MatchPrediction> findByMatch_IdAndParticipant_ParticipantIdOrderByCycleNumberDescInningsNumberDescOverNumberDescIdDesc(
            String matchId,
            String participantId
    );

    Optional<MatchPrediction> findFirstByMatch_IdAndParticipant_ParticipantIdAndInningsNumberAndOverNumberOrderByCycleNumberDesc(
            String matchId,
            String participantId,
            int inningsNumber,
            int overNumber
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select prediction
            from MatchPrediction prediction
            where prediction.match.id = :matchId
              and prediction.cycleNumber = :cycle
              and prediction.inningsNumber = :innings
              and prediction.overNumber = :overNumber
              and prediction.resolved = false
            """)
    List<MatchPrediction> findUnresolvedWindowForUpdate(
            @Param("matchId") String matchId,
            @Param("cycle") int cycle,
            @Param("innings") int innings,
            @Param("overNumber") int overNumber
    );
}
