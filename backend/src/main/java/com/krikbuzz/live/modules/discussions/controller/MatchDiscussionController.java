package com.krikbuzz.live.modules.discussions.controller;

import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageRequest;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageResponse;
import com.krikbuzz.live.modules.discussions.dto.DiscussionPageResponse;
import com.krikbuzz.live.modules.auth.security.AuthenticatedUser;
import com.krikbuzz.live.modules.discussions.service.ChatModerationService;
import com.krikbuzz.live.modules.discussions.service.MatchDiscussionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/matches/{matchId}/discussion")
public class MatchDiscussionController {

    private final MatchDiscussionService discussionService;
    private final ChatModerationService moderationService;

    public MatchDiscussionController(
            MatchDiscussionService discussionService,
            ChatModerationService moderationService
    ) {
        this.discussionService = discussionService;
        this.moderationService = moderationService;
    }

    @GetMapping
    public DiscussionPageResponse getMessages(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam(required = false)
            @Min(1)
            Long beforeId,
            @RequestParam(required = false)
            @Min(1)
            Long afterId,
            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int limit
    ) {
        return discussionService.getMessages(matchId, beforeId, afterId, limit);
    }

    @PostMapping
    public DiscussionMessageResponse postMessage(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @Valid @RequestBody DiscussionMessageRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        discussionService.verifyMessageTargetExists(matchId, null);
        moderationService.validateAndConsume("user:" + user.id(), request.content());
        return discussionService.postMessage(
                matchId,
                new DiscussionMessageRequest(user.participantId(), request.content())
        );
    }

    @PostMapping("/{parentMessageId}/replies")
    public DiscussionMessageResponse reply(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @PathVariable
            @Min(1)
            long parentMessageId,
            @Valid @RequestBody DiscussionMessageRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        discussionService.verifyMessageTargetExists(matchId, parentMessageId);
        moderationService.validateAndConsume("user:" + user.id(), request.content());
        return discussionService.reply(
                matchId,
                parentMessageId,
                new DiscussionMessageRequest(user.participantId(), request.content())
        );
    }
}
