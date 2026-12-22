package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.CommentaryResponse;
import com.krikbuzz.live.entity.MatchCommentary;
import com.krikbuzz.live.exception.MatchNotFoundException;
import com.krikbuzz.live.repository.MatchCommentaryRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CommentaryQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MatchRepository matchRepository;
    private final MatchCommentaryRepository commentaryRepository;

    public CommentaryQueryService(
            MatchRepository matchRepository,
            MatchCommentaryRepository commentaryRepository
    ) {
        this.matchRepository = matchRepository;
        this.commentaryRepository = commentaryRepository;
    }

    @Transactional(readOnly = true)
    public List<CommentaryResponse> getRecentCommentary(String matchId, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Commentary limit must be between 1 and 100.");
        }
        if (!matchRepository.existsById(matchId)) {
            throw new MatchNotFoundException(matchId);
        }
        return commentaryRepository.findByMatch_IdOrderByCreatedAtDescIdDesc(
                        matchId,
                        PageRequest.of(0, limit)
                ).stream()
                .map(this::toResponse)
                .toList();
    }

    private CommentaryResponse toResponse(MatchCommentary commentary) {
        return new CommentaryResponse(
                commentary.getId(),
                commentary.getMatch().getId(),
                commentary.getDeliverySeq(),
                commentary.getEventType(),
                commentary.getSource(),
                commentary.getInnings(),
                commentary.getOverNumber(),
                commentary.getBallNumber(),
                commentary.getBatsman(),
                commentary.getBowler(),
                commentary.getCommentaryText(),
                commentary.getCreatedAt()
        );
    }
}
