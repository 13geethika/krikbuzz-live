package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchInnings;
import com.krikbuzz.live.entity.MatchStatus;
import com.krikbuzz.live.repository.MatchInningsRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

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
        when(repository.existsById(DemoMatchService.DEMO_MATCH_ID))
                .thenAnswer(invocation -> exists.get());
        when(repository.save(any(Match.class))).thenAnswer(invocation -> {
            exists.set(true);
            return invocation.getArgument(0);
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
        when(inningsRepository.findByMatch_IdOrderByInningsNumberAsc("demo"))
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
}
