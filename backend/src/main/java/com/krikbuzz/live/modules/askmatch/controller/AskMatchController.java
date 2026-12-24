package com.krikbuzz.live.modules.askmatch.controller;

import com.krikbuzz.live.modules.askmatch.dto.AskMatchRequest;
import com.krikbuzz.live.modules.askmatch.dto.AskMatchResponse;
import com.krikbuzz.live.modules.askmatch.service.AskMatchService;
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
@RequestMapping("/api/matches/{matchId}/ask")
public class AskMatchController {

    private final AskMatchService askMatchService;

    public AskMatchController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PostMapping
    public AskMatchResponse ask(
            @PathVariable
            @NotBlank
            @Size(max = 64)
            @Pattern(regexp = "[A-Za-z0-9_-]+")
            String matchId,
            @Valid @RequestBody AskMatchRequest request
    ) {
        return askMatchService.ask(matchId, request.question());
    }
}
