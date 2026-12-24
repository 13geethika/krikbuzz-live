package com.krikbuzz.live.modules.auth.controller;

import com.krikbuzz.live.common.MatchIntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.auth.entity.AppUser;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.matches.entity.MatchStatus;
import com.krikbuzz.live.modules.auth.entity.UserRole;
import com.krikbuzz.live.modules.auth.repository.AppUserRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import com.krikbuzz.live.modules.auth.security.JwtService;
import com.krikbuzz.live.modules.auth.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndRoleApiIntegrationTest extends MatchIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        matchRepository.saveAndFlush(new Match(
                "demo",
                "Harbor Hawks vs Summit Strikers",
                "Harbor Hawks",
                "Summit Strikers",
                MatchStatus.LIVE,
                20,
                2
        ));
    }

    @Test
    void signsUpAsFanWithHashedPasswordAndIgnoresClientRoleEscalation() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"FAN@Example.com\",\"password\":\"StrongPass123!\",\"name\":\"Riya Sharma\",\"role\":\"admin\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("fan@example.com"))
                .andExpect(jsonPath("$.user.name").value("Riya Sharma"))
                .andExpect(jsonPath("$.user.role").value("fan"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = json.path("token").asText();

        AppUser saved = userRepository.findByEmailIgnoreCase("fan@example.com").orElseThrow();
        assertEquals(UserRole.FAN, saved.getRole());
        assertNotEquals("StrongPass123!", saved.getPasswordHash());
        assertTrue(saved.getPasswordHash().startsWith("$2"));

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("fan@example.com"))
                .andExpect(jsonPath("$.role").value("fan"));

        // Duplicate email rejected with 409 Conflict
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@example.com\",\"password\":\"AnotherPass123!\",\"name\":\"Duplicate\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void authenticatesWithLoginAndRejectsInvalidCredentialsAndTamperedTokens() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"player@example.com\",\"password\":\"ValidPass123!\",\"name\":\"Karan Patel\"}"))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"player@example.com\",\"password\":\"ValidPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("Karan Patel"))
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("token").asText();
        String tamperedToken = token.substring(0, token.length() - 2) + (token.endsWith("aa") ? "bb" : "aa");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"player@example.com\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.com\",\"password\":\"ValidPass123!\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("player@example.com"));

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token + "."))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());

        // Passwords exceeding BCrypt's 72-byte limit return 400 Bad Request, never 500.
        String oversizedPassword = "a".repeat(73);
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"longpw@example.com\",\"password\":\"" + oversizedPassword + "\",\"name\":\"Long PW\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"player@example.com\",\"password\":\"" + oversizedPassword + "\"}"))
                .andExpect(status().isBadRequest());

        // Reject alg:none forgery
        String noneHeader = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes());
        String fakePayload = token.split("\\.")[1];
        assertFalse(jwtService.parseToken(noneHeader + "." + fakePayload + ".").isPresent());
    }

    @Test
    void enforcesAdminRoleForMatchSimulation() throws Exception {
        // 1. Unauthenticated -> 401
        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized());

        // 2. Fan -> 403
        String fanToken = signupAndGetToken("fan-sim@example.com", "FanPass123!", "Fan User");
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // 3. Admin -> 200
        assertTrue(authService.ensureAdminUser("admin@example.com", "AdminPass123!", "Match Admin"));
        String adminToken = loginAndGetToken("admin@example.com", "AdminPass123!");
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(1))
                .andExpect(jsonPath("$.innings").value(1));

        // 4. Non-live match -> 409
        Match match = matchRepository.findById("demo").orElseThrow();
        match.setStatus(MatchStatus.COMPLETED);
        matchRepository.saveAndFlush(match);
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // 5. Missing match -> 404
        mockMvc.perform(post("/api/matches/missing/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsExpiredJwtTokens() {
        Instant issuedAt = Instant.parse("2026-12-23T12:00:00Z");
        Clock issuingClock = Clock.fixed(issuedAt, ZoneOffset.UTC);
        Clock expiredClock = Clock.fixed(issuedAt.plusSeconds(120), ZoneOffset.UTC);

        String secret = "test-jwt-secret-key-that-is-at-least-32-bytes-long";
        JwtService issuer = new JwtService(objectMapper, secret, 60, issuingClock);
        JwtService verifier = new JwtService(objectMapper, secret, 60, expiredClock);

        authService.ensureAdminUser("expiry@example.com", "AdminPass123!", "Expiry Admin");
        AppUser user = userRepository.findByEmailIgnoreCase("expiry@example.com").orElseThrow();
        String token = issuer.generateToken(user);

        assertTrue(issuer.parseToken(token).isPresent());
        assertFalse(verifier.parseToken(token).isPresent());
    }

    private String signupAndGetToken(String email, String password, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }
}
