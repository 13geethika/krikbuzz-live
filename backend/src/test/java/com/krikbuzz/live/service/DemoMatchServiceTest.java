package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.repository.MatchRepository;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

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
        AtomicBoolean exists = new AtomicBoolean(false);
        when(repository.existsById(DemoMatchService.DEMO_MATCH_ID))
                .thenAnswer(invocation -> exists.get());
        when(repository.save(any(Match.class))).thenAnswer(invocation -> {
            exists.set(true);
            return invocation.getArgument(0);
        });
        DemoMatchService service = new DemoMatchService(repository);

        assertTrue(service.initializeDemoMatch());
        assertFalse(service.initializeDemoMatch());
        verify(repository).save(any(Match.class));
        verify(repository, org.mockito.Mockito.times(2)).existsById(DemoMatchService.DEMO_MATCH_ID);
    }

    @Test
    void doesNotReplaceAnExistingMatch() {
        MatchRepository repository = mock(MatchRepository.class);
        when(repository.existsById(DemoMatchService.DEMO_MATCH_ID)).thenReturn(true);

        assertFalse(new DemoMatchService(repository).initializeDemoMatch());
    }
}
