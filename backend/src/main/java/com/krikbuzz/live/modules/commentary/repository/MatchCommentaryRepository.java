package com.krikbuzz.live.modules.commentary.repository;

import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.commentary.entity.MatchCommentary;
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
