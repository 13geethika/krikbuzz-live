package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.beans.factory.annotation.Value;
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
    private static final String LEGACY_OVERS_RESULT =
            "Legacy demo archived after recorded legal balls exceeded its format; score and deliveries retained.";

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;
    private final String demoMatchId;

    public LegacyDemoMatchStateRepairService(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository,
            @Value("${app.demo.match-id:demo}") String demoMatchId
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.demoMatchId = demoMatchId;
    }

    @Transactional
    public boolean repairDemoMatch() {
        return repairDemoMatch(demoMatchId);
    }

    @Transactional
    public boolean repairDemoMatch(String matchId) {
        Optional<Match> result = matchRepository.findById(matchId);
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

        List<MatchInnings> innings = inningsRepository
                .findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId());
        int currentInnings = match.getCurrentInnings();
        if (currentInnings < 1 || currentInnings > match.getInningsLimit()) {
            currentInnings = innings.stream()
                    .filter(item -> item.getCycleNumber() == match.getCurrentCycle())
                    .filter(item -> !item.isCompleted())
                    .map(MatchInnings::getInningsNumber)
                    .filter(number -> number >= 1 && number <= match.getInningsLimit())
                    .max(Comparator.naturalOrder())
                    .orElseGet(() -> Math.max(1, Math.min(match.getCurrentInnings(), match.getInningsLimit())));
            match.setCurrentInnings(currentInnings);
            changed = true;
        }

        int activeInningsNumber = currentInnings;
        int legalBallLimit = match.getOversLimit() * 6;
        boolean legacyOversExceeded = match.getLegalBalls() > legalBallLimit
                || innings.stream().anyMatch(item -> item.getCycleNumber() == match.getCurrentCycle()
                && item.getInningsNumber() == activeInningsNumber
                && item.getLegalBalls() > legalBallLimit);
        if (legacyOversExceeded) {
            if (match.getStatus() != MatchStatus.ARCHIVED) {
                match.setStatus(MatchStatus.ARCHIVED);
                changed = true;
            }
            if (match.getResult() == null) {
                match.setResult(LEGACY_OVERS_RESULT);
                changed = true;
            }
            for (MatchInnings item : innings) {
                if (item.getCycleNumber() == match.getCurrentCycle()
                        && item.getInningsNumber() == activeInningsNumber
                        && item.getLegalBalls() > legalBallLimit
                        && !item.isCompleted()) {
                    item.setCompleted(true);
                    if (item.getResult() == null) {
                        item.setResult(match.getResult());
                    }
                    changed = true;
                }
            }
        }

        boolean hasCurrentInnings = innings.stream()
                .anyMatch(item -> item.getCycleNumber() == match.getCurrentCycle()
                        && item.getInningsNumber() == activeInningsNumber);
        if (!hasCurrentInnings) {
            MatchInnings restored = new MatchInnings(
                    match,
                    match.getCurrentCycle(),
                    currentInnings,
                    battingTeam(match, currentInnings),
                    bowlingTeam(match, currentInnings),
                    match.getTargetRuns()
            );
            restored.setTotalRuns(match.getTotalRuns());
            restored.setWickets(match.getWickets());
            restored.setLegalBalls(match.getLegalBalls());
            restored.setCompleted(match.getStatus() != MatchStatus.LIVE);
            restored.setResult(match.getResult());
            inningsRepository.save(restored);
            changed = true;
        }

        if (legacyOversExceeded) {
            for (MatchInnings item : innings) {
                if (item.getInningsNumber() == activeInningsNumber && !item.isCompleted()) {
                    item.setCompleted(true);
                    if (item.getResult() == null) {
                        item.setResult(match.getResult());
                    }
                    inningsRepository.save(item);
                    changed = true;
                }
            }
        }

        if (changed) {
            matchRepository.save(match);
            logger.warn("Repaired legacy demo match '{}' lifecycle metadata; persisted scores and deliveries were preserved.",
                    matchId);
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
