package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.LeaderboardResponse;
import com.krikbuzz.live.dto.OpenPredictionResponse;
import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.dto.PredictionResultsResponse;
import com.krikbuzz.live.dto.PredictionSubmissionRequest;
import com.krikbuzz.live.service.FanPredictionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
@RequestMapping("/api/matches/{matchId}")
public class FanPredictionController {

    private final FanPredictionService predictionService;

    public FanPredictionController(FanPredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @GetMapping("/predictions/open")
    public OpenPredictionResponse getOpenPrediction(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "local-[A-Za-z0-9_-]{1,58}")
            String participantId
    ) {
        return predictionService.getOpenPrediction(matchId, participantId);
    }

    @PostMapping("/predictions")
    public PredictionResponse submitPrediction(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @Valid @RequestBody PredictionSubmissionRequest request
    ) {
        return predictionService.submit(matchId, request);
    }

    @GetMapping("/predictions/results")
    public PredictionResultsResponse getResults(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "local-[A-Za-z0-9_-]{1,58}")
            String participantId
    ) {
        return predictionService.getResults(matchId, participantId);
    }

    @GetMapping("/leaderboard")
    public LeaderboardResponse getLeaderboard(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int limit
    ) {
        return predictionService.getLeaderboard(matchId, limit);
    }
}
