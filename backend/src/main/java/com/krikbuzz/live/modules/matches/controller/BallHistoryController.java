package com.krikbuzz.live.modules.matches.controller;

import com.krikbuzz.live.modules.matches.dto.BallHistoryResponse;
import com.krikbuzz.live.modules.matches.service.BallHistoryService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/matches/{matchId}/balls")
public class BallHistoryController {

    private final BallHistoryService ballHistoryService;

    public BallHistoryController(BallHistoryService ballHistoryService) {
        this.ballHistoryService = ballHistoryService;
    }

    @GetMapping
    public BallHistoryResponse getBalls(
            @PathVariable
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam(defaultValue = "0")
            @Min(0)
            Long since,
            @RequestParam(required = false)
            @Min(0)
            Long cursor,
            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int limit
    ) {
        return ballHistoryService.getBalls(matchId, cursor == null ? since : cursor, limit);
    }
}
