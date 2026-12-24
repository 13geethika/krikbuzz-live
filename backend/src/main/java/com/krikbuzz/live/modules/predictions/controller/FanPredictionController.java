package com.krikbuzz.live.modules.predictions.controller;

import com.krikbuzz.live.modules.predictions.dto.LeaderboardResponse;
import com.krikbuzz.live.modules.predictions.dto.OpenPredictionResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionResultsResponse;
import com.krikbuzz.live.modules.predictions.dto.PredictionSubmissionRequest;
import com.krikbuzz.live.modules.auth.security.AuthenticatedUser;
import com.krikbuzz.live.modules.predictions.service.FanPredictionService;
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
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return predictionService.getOpenPrediction(matchId, user == null ? null : user.participantId());
    }

    @PostMapping("/predictions")
    public PredictionResponse submitPrediction(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @Valid @RequestBody PredictionSubmissionRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        PredictionSubmissionRequest boundRequest = new PredictionSubmissionRequest(
                user.participantId(),
                request.innings(),
                request.overNumber(),
                request.predictedRunBucket(),
                request.wicketInOver(),
                request.bucket()
        );
        return predictionService.submit(matchId, boundRequest);
    }

    @GetMapping("/predictions/results")
    public PredictionResultsResponse getResults(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return predictionService.getResults(matchId, user.participantId());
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
