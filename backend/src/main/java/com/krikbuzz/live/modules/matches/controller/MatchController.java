package com.krikbuzz.live.modules.matches.controller;

import com.krikbuzz.live.modules.matches.dto.BallResponse;
import com.krikbuzz.live.modules.matches.dto.MatchResponse;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.service.MatchEventPublisher;
import com.krikbuzz.live.modules.matches.service.MatchService;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final MatchSimulationService matchSimulationService;
    private final MatchEventPublisher matchEventPublisher;

    public MatchController(
            MatchService matchService,
            MatchSimulationService matchSimulationService,
            MatchEventPublisher matchEventPublisher
    ) {
        this.matchService = matchService;
        this.matchSimulationService = matchSimulationService;
        this.matchEventPublisher = matchEventPublisher;
    }

    @GetMapping
    public List<MatchResponse> getMatches() {
        return matchService.getMatches();
    }

    @PostMapping("/{matchId}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public BallResponse simulateNextDelivery(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId
    ) {
        BallDelivery delivery = matchSimulationService.simulateNextDelivery(matchId);
        return matchEventPublisher.toBallResponse(delivery);
    }
}
