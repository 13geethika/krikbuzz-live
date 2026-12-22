package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.CommentaryEventType;
import com.krikbuzz.live.entity.MatchCommentary;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatchCommentaryRepository extends JpaRepository<MatchCommentary, Long> {

    boolean existsByMatch_IdAndDeliverySeqAndEventType(
            String matchId,
            long deliverySeq,
            CommentaryEventType eventType
    );

    List<MatchCommentary> findByMatch_IdOrderByCreatedAtDescIdDesc(String matchId, Pageable pageable);
}
