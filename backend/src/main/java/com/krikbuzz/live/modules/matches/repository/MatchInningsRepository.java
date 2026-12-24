package com.krikbuzz.live.modules.matches.repository;

import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchInningsRepository extends JpaRepository<MatchInnings, Long> {

    Optional<MatchInnings> findByMatch_IdAndCycleNumberAndInningsNumber(
            String matchId,
            int cycleNumber,
            int inningsNumber
    );

    Optional<MatchInnings> findFirstByMatch_IdAndInningsNumberOrderByCycleNumberDesc(
            String matchId,
            int inningsNumber
    );

    List<MatchInnings> findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(String matchId);

    List<MatchInnings> findByMatch_IdAndCycleNumberOrderByInningsNumberAsc(String matchId, int cycleNumber);

    default Optional<MatchInnings> findByMatch_IdAndInningsNumber(String matchId, int inningsNumber) {
        return findFirstByMatch_IdAndInningsNumberOrderByCycleNumberDesc(matchId, inningsNumber);
    }

    default List<MatchInnings> findByMatch_IdOrderByInningsNumberAsc(String matchId) {
        return findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(matchId);
    }
}
