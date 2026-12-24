package com.krikbuzz.live.modules.commentary.service;

import com.krikbuzz.live.modules.matches.service.MatchEventPublisher;
import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.commentary.entity.MatchCommentary;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;
import com.krikbuzz.live.modules.commentary.repository.MatchCommentaryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class JpaCommentaryPersistence implements CommentaryPersistence {

    private final MatchCommentaryRepository commentaryRepository;
    private final MatchRepository matchRepository;
    private final MatchEventPublisher eventPublisher;

    public JpaCommentaryPersistence(
            MatchCommentaryRepository commentaryRepository,
            MatchRepository matchRepository,
            MatchEventPublisher eventPublisher
    ) {
        this.commentaryRepository = commentaryRepository;
        this.matchRepository = matchRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(CommentaryContext context) {
        return commentaryRepository.existsByMatch_IdAndDeliverySeqAndEventType(
                context.matchId(),
                context.deliverySeq(),
                context.eventType()
        );
    }

    @Override
    @Transactional
    public Optional<CommentaryResponse> saveIfAbsent(
            CommentaryContext context,
            String text,
            CommentarySource source
    ) {
        if (exists(context)) {
            return Optional.empty();
        }
        Match match = matchRepository.getReferenceById(context.matchId());
        MatchCommentary commentary = new MatchCommentary(
                match,
                context.deliverySeq(),
                context.eventType(),
                source,
                context.innings(),
                context.overNumber(),
                context.ballNumber(),
                context.batsman(),
                context.bowler(),
                text
        );
        MatchCommentary saved = commentaryRepository.saveAndFlush(commentary);
        CommentaryResponse response = toResponse(saved);
        eventPublisher.publishCommentary(response);
        return Optional.of(response);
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
