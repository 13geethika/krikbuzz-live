package com.krikbuzz.live.modules.commentary.controller;

import com.krikbuzz.live.modules.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.modules.commentary.service.CommentaryQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/matches/{matchId}/commentary")
public class CommentaryController {

    private final CommentaryQueryService commentaryQueryService;

    public CommentaryController(CommentaryQueryService commentaryQueryService) {
        this.commentaryQueryService = commentaryQueryService;
    }

    @GetMapping
    public List<CommentaryResponse> getRecentCommentary(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return commentaryQueryService.getRecentCommentary(matchId, limit);
    }
}
