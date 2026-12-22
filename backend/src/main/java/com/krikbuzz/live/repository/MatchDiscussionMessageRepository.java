package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.MatchDiscussionMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchDiscussionMessageRepository extends JpaRepository<MatchDiscussionMessage, Long> {

    List<MatchDiscussionMessage> findAllByOrderByIdDesc();

    Optional<MatchDiscussionMessage> findByIdAndMatch_Id(long id, String matchId);

    List<MatchDiscussionMessage> findByMatch_IdOrderByIdDesc(String matchId, Pageable pageable);

    List<MatchDiscussionMessage> findByMatch_IdAndIdLessThanOrderByIdDesc(
            String matchId,
            long beforeId,
            Pageable pageable
    );

    List<MatchDiscussionMessage> findByMatch_IdAndIdGreaterThanOrderByIdAsc(
            String matchId,
            long afterId,
            Pageable pageable
    );
}
