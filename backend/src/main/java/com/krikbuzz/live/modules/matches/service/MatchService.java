package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.dto.MatchResponse;
import com.krikbuzz.live.modules.matches.dto.InningsResponse;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;
    private final CricketScoringService scoringService;

    public MatchService(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository,
            CricketScoringService scoringService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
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
                match.getCurrentCycle(),
                match.getTotalRuns(),
                match.getWickets(),
                match.getLegalBalls(),
                scoringService.formatOvers(match.getLegalBalls()),
                scoringService.calculateRunRate(match.getTotalRuns(), match.getLegalBalls()),
                match.getOversLimit(),
                match.getTargetRuns(),
                match.getResult(),
                match.getLastDeliverySeq(),
                inningsRepository.findByMatch_IdOrderByInningsNumberAsc(match.getId()).stream()
                        .map(innings -> new InningsResponse(
                                innings.getCycleNumber(),
                                innings.getInningsNumber(),
                                innings.getBattingTeam(),
                                innings.getBowlingTeam(),
                                innings.getTotalRuns(),
                                innings.getWickets(),
                                innings.getLegalBalls(),
                                scoringService.formatOvers(innings.getLegalBalls()),
                                innings.getTargetRuns(),
                                innings.isCompleted(),
                                innings.getResult()
                        ))
                        .toList()
        );
    }
}
