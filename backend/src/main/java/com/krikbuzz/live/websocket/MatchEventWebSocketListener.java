package com.krikbuzz.live.websocket;

import com.krikbuzz.live.dto.MatchEventMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class MatchEventWebSocketListener {

    private final MatchWebSocketHandler webSocketHandler;

    public MatchEventWebSocketListener(MatchWebSocketHandler webSocketHandler) {
        this.webSocketHandler = webSocketHandler;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishCommittedEvent(MatchEventMessage event) {
        webSocketHandler.broadcast(event);
    }
}
