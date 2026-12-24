package com.krikbuzz.live.modules.commentary.websocket;

import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.commentary.service.CommentaryGenerationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(name = "app.commentary.generation.enabled", havingValue = "true", matchIfMissing = true)
public class CommentaryEventListener {

    private static final Logger logger = LoggerFactory.getLogger(CommentaryEventListener.class);

    private final CommentaryGenerationService commentaryGenerationService;

    public CommentaryEventListener(CommentaryGenerationService commentaryGenerationService) {
        this.commentaryGenerationService = commentaryGenerationService;
    }

    @Async("commentaryTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void generateCommittedCommentary(MatchEventMessage event) {
        if (event.type() != MatchEventType.DELIVERY
                && event.type() != MatchEventType.INNINGS_COMPLETED
                && event.type() != MatchEventType.MATCH_COMPLETED) {
            return;
        }
        try {
            commentaryGenerationService.generateFor(event);
        } catch (RuntimeException exception) {
            logger.error("Could not persist commentary for match {} delivery {}",
                    event.matchId(), event.seq(), exception);
        }
    }
}
