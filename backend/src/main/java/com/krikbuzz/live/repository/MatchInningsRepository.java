package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.MatchInnings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchInningsRepository extends JpaRepository<MatchInnings, Long> {

    Optional<MatchInnings> findByMatch_IdAndInningsNumber(String matchId, int inningsNumber);

    List<MatchInnings> findByMatch_IdOrderByInningsNumberAsc(String matchId);
}
