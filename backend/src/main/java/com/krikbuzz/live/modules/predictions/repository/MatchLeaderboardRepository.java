package com.krikbuzz.live.modules.predictions.repository;

import com.krikbuzz.live.modules.predictions.entity.MatchLeaderboardEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchLeaderboardRepository extends JpaRepository<MatchLeaderboardEntry, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MatchLeaderboardEntry> findByMatch_IdAndParticipant_ParticipantId(
            String matchId,
            String participantId
    );

    @Query("""
            select entry
            from MatchLeaderboardEntry entry
            where entry.match.id = :matchId
            order by entry.totalPoints desc,
                     entry.correctRunPredictions desc,
                     entry.correctWicketPredictions desc,
                     entry.participant.participantId asc
            """)
    List<MatchLeaderboardEntry> findRankedForMatch(
            @Param("matchId") String matchId,
            Pageable pageable
    );
}
