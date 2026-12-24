package com.krikbuzz.live.modules.commentary.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.krikbuzz.live.modules.commentary.entity.CommentaryEventType;
import com.krikbuzz.live.modules.commentary.entity.CommentarySource;
import com.krikbuzz.live.modules.matches.entity.BallDelivery;
import com.krikbuzz.live.modules.matches.entity.ExtraType;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.commentary.entity.MatchCommentary;
import com.krikbuzz.live.modules.matches.entity.MatchInnings;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.matches.dto.MatchEventMessage;
import com.krikbuzz.live.modules.matches.dto.MatchEventType;
import com.krikbuzz.live.modules.matches.repository.BallDeliveryRepository;
import com.krikbuzz.live.modules.commentary.repository.MatchCommentaryRepository;
import com.krikbuzz.live.modules.matches.repository.MatchInningsRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.commentary.service.CommentaryGenerationService;
import com.krikbuzz.live.modules.matches.service.DeliveryOutcome;
import com.krikbuzz.live.modules.matches.service.MatchSimulationService;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.commentary.generation.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommentaryApiIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MatchCommentaryRepository commentaryRepository;

    @Autowired
    private BallDeliveryRepository ballDeliveryRepository;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchInningsRepository inningsRepository;

    @Autowired
    private CommentaryGenerationService commentaryGenerationService;

    @Autowired
    private MatchSimulationService matchSimulationService;

    @BeforeEach
    void setUp() {
        commentaryRepository.deleteAll();
        inningsRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        matchRepository.deleteAll();

        Match match = matchRepository.save(new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE
        ));
        MatchInnings innings = new MatchInnings(
                match, 1, "Harbor Hawks", "Summit Strikers", null
        );
        innings.setTotalRuns(8);
        innings.setLegalBalls(2);
        inningsRepository.saveAndFlush(innings);
        BallDelivery firstDelivery = ballDeliveryRepository.saveAndFlush(delivery(match, 1));
        BallDelivery secondDelivery = ballDeliveryRepository.saveAndFlush(delivery(match, 2));
        commentaryRepository.saveAndFlush(commentary(match, firstDelivery.getSeq(), "First event"));
        commentaryRepository.saveAndFlush(commentary(match, secondDelivery.getSeq(), "Latest event"));
    }

    @Test
    void returnsNewestCommentaryFirstAndRespectsTheBoundedLimit() throws Exception {
        mockMvc.perform(get("/api/matches/demo/commentary")
                        .param("limit", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].deliverySeq").value(2))
                .andExpect(jsonPath("$[0].text").value("Latest event"))
                .andExpect(jsonPath("$[0].source").value("FALLBACK"));
    }

    @Test
    void returnsNotFoundForUnknownMatchAndRejectsInvalidLimits() throws Exception {
        mockMvc.perform(get("/api/matches/missing/commentary"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/matches/demo/commentary").param("limit", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generatesFallbackCommentaryFromPersistedDeliveryAndAvoidsDuplicates() {
        commentaryRepository.deleteAll();
        MatchEventMessage event = new MatchEventMessage(
                MatchEventType.DELIVERY, "demo", 2, null, null, null, null
        );

        commentaryGenerationService.generateFor(event);
        commentaryGenerationService.generateFor(event);

        org.junit.jupiter.api.Assertions.assertEquals(1, commentaryRepository.count());
        MatchCommentary saved = commentaryRepository.findAll().get(0);
        org.junit.jupiter.api.Assertions.assertEquals(2, saved.getDeliverySeq());
        org.junit.jupiter.api.Assertions.assertEquals(CommentarySource.FALLBACK, saved.getSource());
        org.junit.jupiter.api.Assertions.assertTrue(saved.getCommentaryText().contains("8/0"));
    }

    @Test
    void persistsCommentaryForOrdinaryDeliveriesAndExtras() {
        commentaryRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setTotalRuns(8);
        match.setLegalBalls(2);
        matchRepository.saveAndFlush(match);

        matchSimulationService.recordDelivery("demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 0, ExtraType.NONE, false, null));
        matchSimulationService.recordDelivery("demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null));
        matchSimulationService.recordDelivery("demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(2, 0, ExtraType.NONE, false, null));

        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            org.junit.jupiter.api.Assertions.assertEquals(3, commentaryRepository.count());
            org.junit.jupiter.api.Assertions.assertTrue(commentaryRepository.findAll().stream()
                    .allMatch(item -> item.getEventType() == CommentaryEventType.DELIVERY));
        });
    }

    @Test
    void persistsCommentaryForNewlySimulatedBoundariesAndWickets() {
        commentaryRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setTotalRuns(8);
        match.setLegalBalls(2);
        matchRepository.saveAndFlush(match);

        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(4, 0, ExtraType.NONE, false, null)
        );
        matchSimulationService.recordDelivery(
                "demo", "Aarav Mehta", "Jack Morgan",
                new DeliveryOutcome(0, 0, ExtraType.NONE, true, "BOWLED")
        );

        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            org.junit.jupiter.api.Assertions.assertEquals(2, commentaryRepository.count());
            Set<CommentaryEventType> eventTypes = commentaryRepository.findAll().stream()
                    .map(MatchCommentary::getEventType)
                    .collect(java.util.stream.Collectors.toSet());
            org.junit.jupiter.api.Assertions.assertEquals(
                    Set.of(CommentaryEventType.BOUNDARY, CommentaryEventType.WICKET),
                    eventTypes
            );
        });
    }

    @Test
    void retainsTheCompletedCycleResultInAsynchronousMatchCommentary() {
        commentaryRepository.deleteAll();
        inningsRepository.deleteAll();
        ballDeliveryRepository.deleteAll();
        matchRepository.deleteAll();
        matchRepository.saveAndFlush(new Match(
                "demo", "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks", "Summit Strikers", MatchStatus.LIVE, 1, 2
        ));

        for (int ball = 0; ball < 6; ball++) {
            matchSimulationService.recordDelivery(
                    "demo", "Aarav Mehta", "Jack Morgan",
                    new DeliveryOutcome(0, 0, ExtraType.NONE, false, null)
            );
        }
        matchSimulationService.recordDelivery(
                "demo", "Oliver Bennett", "Arjun Nair",
                new DeliveryOutcome(1, 0, ExtraType.NONE, false, null)
        );

        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            MatchCommentary resultCommentary = commentaryRepository.findAll().stream()
                    .filter(item -> item.getEventType() == CommentaryEventType.MATCH_COMPLETED)
                    .findFirst()
                    .orElseThrow();
            org.junit.jupiter.api.Assertions.assertTrue(
                    resultCommentary.getCommentaryText().contains("Summit Strikers won by 10 wickets")
            );
        });
        org.junit.jupiter.api.Assertions.assertEquals(MatchStatus.LIVE,
                matchRepository.findById("demo").orElseThrow().getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(2,
                matchRepository.findById("demo").orElseThrow().getCurrentCycle());
    }

    private BallDelivery delivery(Match match, long seq) {
        BallDelivery delivery = new BallDelivery(
                match, seq, 1, 0, (int) seq, "Aarav Mehta", "Jack Morgan",
                4, 0, ExtraType.NONE, false, null
        );
        delivery.setTotalRuns(4);
        delivery.setLegalDelivery(true);
        return delivery;
    }

    private MatchCommentary commentary(Match match, long seq, String text) {
        return new MatchCommentary(
                match,
                seq,
                CommentaryEventType.BOUNDARY,
                CommentarySource.FALLBACK,
                1,
                0,
                (int) seq,
                "Aarav Mehta",
                "Jack Morgan",
                text
        );
    }
}
