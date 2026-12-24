package com.krikbuzz.live.modules.discussions.controller;

import com.krikbuzz.live.modules.discussions.dto.ChatMessageRequest;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageRequest;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageResponse;
import com.krikbuzz.live.modules.auth.security.AuthenticatedUser;
import com.krikbuzz.live.modules.discussions.service.ChatModerationService;
import com.krikbuzz.live.modules.discussions.service.MatchDiscussionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        discussionService.verifyMessageTargetExists(matchId, null);
        moderationService.validateAndConsume("user:" + user.id(), request.text());
        return discussionService.postMessage(
                matchId,
                new DiscussionMessageRequest(user.participantId(), request.text())
        );
    }
}
