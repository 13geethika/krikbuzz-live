package com.krikbuzz.live.modules.matches.service;

import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoMatchServiceTest {

    @Test
    void initializesTheDemoMatchOnceAndPreservesItOnSubsequentCalls() {
        MatchRepository repository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        AtomicBoolean exists = new AtomicBoolean(false);
        AtomicReference<Match> savedMatch = new AtomicReference<>();
        when(repository.existsById(DemoMatchService.DEMO_MATCH_ID))
                .thenAnswer(invocation -> exists.get());
        when(repository.findById(DemoMatchService.DEMO_MATCH_ID))
                .thenAnswer(invocation -> Optional.ofNullable(savedMatch.get()));
        when(repository.save(any(Match.class))).thenAnswer(invocation -> {
            exists.set(true);
            Match match = invocation.getArgument(0);
            savedMatch.set(match);
            return match;
        });
        DemoMatchService service = new DemoMatchService(
                repository,
                inningsRepository,
                new DemoPlayerRotationService(),
                DemoMatchService.DEMO_MATCH_ID,
                20,
                2
        );

        assertTrue(service.initializeDemoMatch());
        assertFalse(service.initializeDemoMatch());
        verify(repository).save(any(Match.class));
        verify(inningsRepository).save(any(MatchInnings.class));
        verify(repository, org.mockito.Mockito.times(2)).existsById(DemoMatchService.DEMO_MATCH_ID);
    }

    @Test
    void doesNotReplaceAnExistingMatch() {
        MatchRepository repository = mock(MatchRepository.class);
        when(repository.existsById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(true);
        when(repository.findById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(Optional.of(
                new Match("demo", "Harbor Hawks vs Summit Strikers", "Harbor Hawks",
                        "Summit Strikers", MatchStatus.LIVE)
        ));

        assertFalse(new DemoMatchService(
                repository,
                mock(MatchInningsRepository.class),
                new DemoPlayerRotationService(),
                DemoMatchService.DEMO_MATCH_ID,
                20,
                2
        ).initializeDemoMatch());
    }

    @Test
    void startsFreshWithANewIdAndArchivesPreviousDemoWithoutChangingItsScore() {
        MatchRepository repository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match previous = new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        );
        previous.setTotalRuns(149);
        previous.setWickets(8);
        previous.setLegalBalls(120);
        MatchInnings previousInnings = new MatchInnings(
                previous, 1, previous.getTeam1(), previous.getTeam2(), null
        );
        previousInnings.setTotalRuns(149);
        previousInnings.setWickets(8);
        previousInnings.setLegalBalls(120);
        when(repository.findAll()).thenReturn(java.util.List.of(previous));
        when(repository.existsById("demo-2026-12-22")).thenReturn(false);
        when(repository.save(any(Match.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo"))
                .thenReturn(java.util.List.of(previousInnings));
        when(inningsRepository.save(any(MatchInnings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DemoMatchService service = new DemoMatchService(
                repository,
                inningsRepository,
                new DemoPlayerRotationService(),
                "demo-2026-12-22",
                20,
                2
        );

        assertTrue(service.initializeDemoMatch());
        assertEquals(MatchStatus.ARCHIVED, previous.getStatus());
        assertEquals(149, previous.getTotalRuns());
        assertEquals(8, previous.getWickets());
        assertEquals(120, previous.getLegalBalls());
        assertTrue(previousInnings.isCompleted());
        verify(repository, org.mockito.Mockito.times(2)).save(any(Match.class));
    }

    @Test
    void startsANewCycleForAnArchivedDemoWithoutResettingItsSequenceOrHistory() {
        MatchRepository repository = mock(MatchRepository.class);
        MatchInningsRepository inningsRepository = mock(MatchInningsRepository.class);
        Match previous = new Match("demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.ARCHIVED);
        previous.setCurrentCycle(3);
        previous.setCurrentInnings(2);
        previous.setLastDeliverySeq(1593);
        previous.setTotalRuns(360);
        MatchInnings oldInnings = new MatchInnings(
                previous, 3, 2, previous.getTeam2(), previous.getTeam1(), null
        );
        oldInnings.setTotalRuns(360);
        oldInnings.setLegalBalls(187);
        oldInnings.setCompleted(true);
        when(repository.existsById("demo")).thenReturn(true);
        when(repository.findById("demo")).thenReturn(Optional.of(previous));
        when(repository.findAll()).thenReturn(java.util.List.of(previous));
        when(repository.save(any(Match.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(inningsRepository.findByMatch_IdOrderByCycleNumberAscInningsNumberAsc("demo"))
                .thenReturn(java.util.List.of(oldInnings));
        when(inningsRepository.save(any(MatchInnings.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertTrue(new DemoMatchService(
                repository,
                inningsRepository,
                new DemoPlayerRotationService(),
                "demo",
                20,
                2
        ).initializeDemoMatch());

        assertEquals(MatchStatus.LIVE, previous.getStatus());
        assertEquals(4, previous.getCurrentCycle());
        assertEquals(1, previous.getCurrentInnings());
        assertEquals(0, previous.getTotalRuns());
        assertEquals(0, previous.getWickets());
        assertEquals(0, previous.getLegalBalls());
        assertEquals(1593, previous.getLastDeliverySeq());
        assertEquals(360, oldInnings.getTotalRuns());
        assertTrue(oldInnings.isCompleted());
        verify(inningsRepository).save(any(MatchInnings.class));
    }
}
