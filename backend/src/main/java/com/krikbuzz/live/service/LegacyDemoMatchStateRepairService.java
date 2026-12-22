package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchInnings;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.MatchInningsRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class LegacyDemoMatchStateRepairService {

    private static final Logger logger = LoggerFactory.getLogger(LegacyDemoMatchStateRepairService.class);
    private static final int DEFAULT_OVERS_LIMIT = 20;
    private static final int DEFAULT_INNINGS_LIMIT = 2;

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;

    public LegacyDemoMatchStateRepairService(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
    }

    @Transactional
    public boolean repairDemoMatch() {
        Optional<Match> result = matchRepository.findById(DemoMatchService.DEMO_MATCH_ID);
        if (result.isEmpty()) {
            return false;
        }

        Match match = result.get();
        boolean changed = false;
        if (match.getOversLimit() < 1 || match.getOversLimit() > 50) {
            match.setOversLimit(DEFAULT_OVERS_LIMIT);
            changed = true;
        }
        if (match.getInningsLimit() < 1 || match.getInningsLimit() > 2) {
            match.setInningsLimit(DEFAULT_INNINGS_LIMIT);
            changed = true;
        }

        List<MatchInnings> innings = inningsRepository.findByMatch_IdOrderByInningsNumberAsc(match.getId());
        int currentInnings = match.getCurrentInnings();
        if (currentInnings < 1 || currentInnings > match.getInningsLimit()) {
            currentInnings = innings.stream()
                    .filter(item -> !item.isCompleted())
                    .map(MatchInnings::getInningsNumber)
                    .filter(number -> number >= 1 && number <= match.getInningsLimit())
                    .max(Comparator.naturalOrder())
                    .orElseGet(() -> Math.max(1, Math.min(match.getCurrentInnings(), match.getInningsLimit())));
            match.setCurrentInnings(currentInnings);
            changed = true;
        }

        int activeInningsNumber = currentInnings;
        boolean hasCurrentInnings = innings.stream()
                .anyMatch(item -> item.getInningsNumber() == activeInningsNumber);
        if (!hasCurrentInnings) {
            MatchInnings restored = new MatchInnings(
                    match,
                    currentInnings,
                    battingTeam(match, currentInnings),
                    bowlingTeam(match, currentInnings),
                    match.getTargetRuns()
            );
            restored.setTotalRuns(match.getTotalRuns());
            restored.setWickets(match.getWickets());
            restored.setLegalBalls(match.getLegalBalls());
            restored.setCompleted(match.getStatus() == MatchStatus.COMPLETED);
            restored.setResult(match.getResult());
            inningsRepository.save(restored);
            changed = true;
        }

        if (changed) {
            matchRepository.save(match);
            logger.warn("Repaired invalid lifecycle metadata for legacy demo match; persisted scores and deliveries were preserved.");
        }
        return changed;
    }

    private String battingTeam(Match match, int inningsNumber) {
        return inningsNumber % 2 == 1 ? match.getTeam1() : match.getTeam2();
    }

    private String bowlingTeam(Match match, int inningsNumber) {
        return inningsNumber % 2 == 1 ? match.getTeam2() : match.getTeam1();
    }
}
