package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.MatchResponse;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final CricketScoringService scoringService;

    public MatchService(MatchRepository matchRepository, CricketScoringService scoringService) {
        this.matchRepository = matchRepository;
        this.scoringService = scoringService;
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> getMatches() {
        return matchRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::toResponse)
                .toList();
    }

    private MatchResponse toResponse(Match match) {
        return new MatchResponse(
                match.getId(),
                match.getMatchName(),
                match.getTeam1(),
                match.getTeam2(),
                match.getStatus().name(),
                match.getCurrentInnings(),
                match.getTotalRuns(),
                match.getWickets(),
                match.getLegalBalls(),
                scoringService.formatOvers(match.getLegalBalls()),
                scoringService.calculateRunRate(match.getTotalRuns(), match.getLegalBalls())
        );
    }
}
