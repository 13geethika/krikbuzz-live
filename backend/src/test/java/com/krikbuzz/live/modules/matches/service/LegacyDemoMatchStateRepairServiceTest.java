package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LegacyDemoMatchStateRepairServiceTest {

    @Test
    void repairsInvalidDemoFormatAndInningsWithoutReplacingPersistedScores() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                DemoMatchService.DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                0,
                0
        );
        match.setCurrentInnings(0);
        match.setTotalRuns(83);
        match.setWickets(4);
        match.setLegalBalls(41);
        MatchInnings secondInnings = new MatchInnings(
                match, 2, match.getTeam2(), match.getTeam1(), 84
        );
        when(matchRepository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId()))
                .thenReturn(List.of(secondInnings));
        when(matchRepository.save(any(Match.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LegacyDemoMatchStateRepairService service = new LegacyDemoMatchStateRepairService(
                matchRepository, inningsRepository, DemoMatchService.DEMO_MATCH_ID
        );

        assertTrue(service.repairDemoMatch());
        assertEquals(20, match.getOversLimit());
        assertEquals(2, match.getInningsLimit());
        assertEquals(2, match.getCurrentInnings());
        assertEquals(83, match.getTotalRuns());
        assertEquals(4, match.getWickets());
        assertEquals(41, match.getLegalBalls());
        verify(matchRepository).save(match);
    }

    @Test
    void createsOnlyTheMissingCurrentInningsSnapshotAndLeavesOtherRowsUntouched() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                DemoMatchService.DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE
        );
        match.setCurrentInnings(2);
        match.setTotalRuns(35);
        match.setWickets(1);
        match.setLegalBalls(18);
        when(matchRepository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId()))
                .thenReturn(List.of());
        when(inningsRepository.save(any(MatchInnings.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LegacyDemoMatchStateRepairService service = new LegacyDemoMatchStateRepairService(
                matchRepository, inningsRepository, DemoMatchService.DEMO_MATCH_ID
        );

        assertTrue(service.repairDemoMatch());
        verify(inningsRepository).save(any(MatchInnings.class));
        verify(matchRepository).save(match);
        assertEquals(35, match.getTotalRuns());
        assertEquals(1, match.getWickets());
        assertEquals(18, match.getLegalBalls());
    }

    @Test
    void leavesAValidExistingDemoMatchAlone() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                DemoMatchService.DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE
        );
        MatchInnings innings = new MatchInnings(match, 1, match.getTeam1(), match.getTeam2(), null);
        when(matchRepository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId()))
                .thenReturn(List.of(innings));

        assertFalse(new LegacyDemoMatchStateRepairService(
                matchRepository, inningsRepository, DemoMatchService.DEMO_MATCH_ID
        ).repairDemoMatch());
    }

    @Test
    void archivesAnOverLimitLegacyScoreWithoutClampingItOrDroppingItsInnings() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                DemoMatchService.DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE
        );
        match.setTotalRuns(187);
        match.setWickets(8);
        match.setLegalBalls(187);
        MatchInnings innings = new MatchInnings(match, 1, match.getTeam1(), match.getTeam2(), null);
        innings.setTotalRuns(187);
        innings.setWickets(8);
        innings.setLegalBalls(187);
        when(matchRepository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId()))
                .thenReturn(List.of(innings));
        when(matchRepository.save(any(Match.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LegacyDemoMatchStateRepairService service = new LegacyDemoMatchStateRepairService(
                matchRepository, inningsRepository, DemoMatchService.DEMO_MATCH_ID
        );

        assertTrue(service.repairDemoMatch());
        assertEquals(MatchStatus.ARCHIVED, match.getStatus());
        assertEquals(187, match.getLegalBalls());
        assertEquals("31.1", new CricketScoringService().formatOvers(match.getLegalBalls()));
        assertEquals(187, innings.getLegalBalls());
        assertTrue(innings.isCompleted());
        verify(matchRepository).save(match);
    }

    @Test
    void doesNotArchiveAValidCurrentCycleForOversRecordedInHistoricalCycles() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match match = new Match(
                DemoMatchService.DEMO_MATCH_ID,
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                20,
                2
        );
        match.setCurrentCycle(2);
        MatchInnings historicalInnings = new MatchInnings(
                match, 1, 2, match.getTeam2(), match.getTeam1(), null
        );
        historicalInnings.setLegalBalls(187);
        historicalInnings.setCompleted(true);
        MatchInnings currentInnings = new MatchInnings(
                match, 2, 1, match.getTeam1(), match.getTeam2(), null
        );
        when(matchRepository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc(match.getId()))
                .thenReturn(List.of(historicalInnings, currentInnings));

        assertFalse(new LegacyDemoMatchStateRepairService(
                matchRepository, inningsRepository, DemoMatchService.DEMO_MATCH_ID
        ).repairDemoMatch());
        assertEquals(MatchStatus.LIVE, match.getStatus());
        assertEquals(2, match.getCurrentCycle());
        assertEquals(187, historicalInnings.getLegalBalls());
        verify(matchRepository, never()).save(any(Match.class));
    }
}
