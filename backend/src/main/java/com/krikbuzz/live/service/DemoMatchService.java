package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.entity.MatchInnings;
import com.krikbuzz.live.repository.MatchInningsRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

@Service
public class DemoMatchService {

    public static final String DEMO_MATCH_ID = "demo";
    private static final Pattern DEMO_ID_PATTERN = Pattern.compile("demo(?:-[A-Za-z0-9_-]{1,59})?");
    private static final String ARCHIVE_RESULT =
            "Archived for a fresh demo run; original score and delivery history retained.";

    private final MatchRepository matchRepository;
    private final MatchInningsRepository inningsRepository;
    private final DemoPlayerRotationService playerRotationService;
    private final String demoMatchId;
    private final int oversLimit;
    private final int inningsLimit;

    public DemoMatchService(
            MatchRepository matchRepository,
            MatchInningsRepository inningsRepository,
            DemoPlayerRotationService playerRotationService,
            @Value("${app.demo.match-id:demo}") String demoMatchId,
            @Value("${app.demo.overs-limit:20}") int oversLimit,
            @Value("${app.demo.innings-limit:2}") int inningsLimit
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.playerRotationService = playerRotationService;
        this.demoMatchId = demoMatchId;
        this.oversLimit = oversLimit;
        this.inningsLimit = inningsLimit;
    }

    @Transactional
    public boolean initializeDemoMatch() {
        if (!DEMO_ID_PATTERN.matcher(demoMatchId).matches()) {
            throw new IllegalStateException("Demo match ID must be 'demo' or start with 'demo-'.");
        }
        archivePreviousDemoMatches();
        if (matchRepository.existsById(demoMatchId)) {
            return false;
        }
        if (oversLimit < 1 || oversLimit > 50 || inningsLimit < 1 || inningsLimit > 2) {
            throw new IllegalStateException("Demo match format must be 1-50 overs and 1-2 innings.");
        }

        Match match = new Match(
                demoMatchId,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                oversLimit,
                inningsLimit
        );
        Match savedMatch = matchRepository.save(match);
        MatchInnings firstInnings = playerRotationService.initializeInnings(savedMatch);
        inningsRepository.save(firstInnings);
        return true;
    }

    public String getDemoMatchId() {
        return demoMatchId;
    }

    private void archivePreviousDemoMatches() {
        for (Match match : matchRepository.findAll()) {
            boolean previousDemo = (match.getId().equals(DEMO_MATCH_ID)
                    || match.getId().startsWith(DEMO_MATCH_ID + "-"))
                    && !match.getId().equals(demoMatchId);
            if (!previousDemo || match.getStatus() != MatchStatus.LIVE) {
                continue;
            }

            match.setStatus(MatchStatus.ARCHIVED);
            if (match.getResult() == null) {
                match.setResult(ARCHIVE_RESULT);
            }
            for (MatchInnings innings : inningsRepository
                    .findByMatch_IdOrderByInningsNumberAsc(match.getId())) {
                if (!innings.isCompleted()) {
                    innings.setCompleted(true);
                    if (innings.getResult() == null) {
                        innings.setResult(match.getResult());
                    }
                }
            }
            matchRepository.save(match);
        }
    }
}
