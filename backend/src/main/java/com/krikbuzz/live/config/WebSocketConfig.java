package com.krikbuzz.live.config;

import com.krikbuzz.live.modules.matches.websocket.MatchWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MatchWebSocketHandler matchWebSocketHandler;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            MatchWebSocketHandler matchWebSocketHandler,
            @Value("${app.websocket.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}")
            String allowedOrigins
    ) {
        this.matchWebSocketHandler = matchWebSocketHandler;
        this.allowedOrigins = ApiCorsConfig.parseAllowedOrigins(allowedOrigins);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(matchWebSocketHandler, "/ws")
                .setAllowedOriginPatterns(allowedOrigins);
    }
}
