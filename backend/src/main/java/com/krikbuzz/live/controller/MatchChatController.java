package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.ChatMessageRequest;
import com.krikbuzz.live.dto.DiscussionMessageRequest;
import com.krikbuzz.live.dto.DiscussionMessageResponse;
import com.krikbuzz.live.service.ChatModerationService;
import com.krikbuzz.live.service.MatchDiscussionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class MatchChatController {

    private static final String DEFAULT_PARTICIPANT_ID = "local-chat-demo";

    private final MatchDiscussionService discussionService;
    private final ChatModerationService moderationService;

    public MatchChatController(
            MatchDiscussionService discussionService,
            ChatModerationService moderationService
    ) {
        this.discussionService = discussionService;
        this.moderationService = moderationService;
    }

    @PostMapping
    public DiscussionMessageResponse postMessage(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @Valid @RequestBody ChatMessageRequest request,
            HttpServletRequest servletRequest
    ) {
        moderationService.validateAndConsume(servletRequest.getRemoteAddr(), request.text());
        String participantId = request.participantId() == null
                ? DEFAULT_PARTICIPANT_ID
                : request.participantId();
        return discussionService.postMessage(matchId, new DiscussionMessageRequest(participantId, request.text()));
    }
}
