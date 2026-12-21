package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemoMatchService {

    public static final String DEMO_MATCH_ID = "demo";

    private final MatchRepository matchRepository;

    public DemoMatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @Transactional
    public boolean initializeDemoMatch() {
        if (matchRepository.existsById(DEMO_MATCH_ID)) {
            return false;
        }

        Match match = new Match(
                DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE
        );
        matchRepository.save(match);
        return true;
    }
}
