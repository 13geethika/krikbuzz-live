package com.krikbuzz.live.modules.auth.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.modules.auth.entity.AppUser;
import com.krikbuzz.live.modules.auth.entity.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger logger = LoggerFactory.getLogger(JwtService.class);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final int MIN_SECRET_BYTES = 32;
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final byte[] signingKey;
    private final long expirationSeconds;
    private final Clock clock;

    @Autowired
    public JwtService(
            ObjectMapper objectMapper,
            @Value("${app.auth.jwt.secret:}") String configuredSecret,
            @Value("${app.auth.jwt.expiration-seconds:86400}") long expirationSeconds
    ) {
        this(objectMapper, configuredSecret, expirationSeconds, Clock.systemUTC());
    }

    public JwtService(
            ObjectMapper objectMapper,
            String configuredSecret,
            long expirationSeconds,
            Clock clock
    ) {
        this.objectMapper = objectMapper;
        this.signingKey = resolveSigningKey(configuredSecret);
        this.expirationSeconds = Math.max(60, expirationSeconds);
        this.clock = clock;
    }

    public String generateToken(AppUser user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(expirationSeconds);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", Long.toString(user.getId()));
        payload.put("email", user.getEmail());
        payload.put("name", user.getName());
        payload.put("role", user.getRole().value());
        payload.put("participantId", user.getParticipant().getParticipantId());
        payload.put("jti", UUID.randomUUID().toString());
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        try {
            String headerPart = URL_ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String payloadPart = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
            String signingInput = headerPart + "." + payloadPart;
            String signaturePart = URL_ENCODER.encodeToString(sign(signingInput));
            return signingInput + "." + signaturePart;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize JWT payload.", exception);
        }
    }

    public Optional<AuthenticatedUser> parseToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            return Optional.empty();
        }

        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] providedSignature = URL_DECODER.decode(parts[2]);
            byte[] expectedSignature = sign(signingInput);
            if (!MessageDigest.isEqual(providedSignature, expectedSignature)) {
                return Optional.empty();
            }

            JsonNode header = objectMapper.readTree(URL_DECODER.decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                return Optional.empty();
            }

            JsonNode payload = objectMapper.readTree(URL_DECODER.decode(parts[1]));
            JsonNode expNode = payload.path("exp");
            if (!expNode.isIntegralNumber()) {
                return Optional.empty();
            }
            long expiresAt = expNode.asLong();
            if (expiresAt <= clock.instant().getEpochSecond()) {
                return Optional.empty();
            }

            long userId = Long.parseLong(payload.path("sub").asText());
            if (userId <= 0) {
                return Optional.empty();
            }
            String email = payload.path("email").asText(null);
            String name = payload.path("name").asText(null);
            String rawRole = payload.path("role").asText(null);
            String participantId = payload.path("participantId").asText(null);
            if (email == null || email.isBlank()
                    || name == null || name.isBlank()
                    || rawRole == null || rawRole.isBlank()
                    || participantId == null || participantId.isBlank()) {
                return Optional.empty();
            }

            UserRole role = UserRole.valueOf(rawRole.toUpperCase(Locale.ROOT));
            return Optional.of(new AuthenticatedUser(userId, email, name, role, participantId));
        } catch (IllegalArgumentException | java.io.IOException exception) {
            return Optional.empty();
        }
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingKey, HMAC_ALGORITHM));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not compute JWT HMAC signature.", exception);
        }
    }

    private byte[] resolveSigningKey(String configuredSecret) {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            byte[] keyBytes = configuredSecret.trim().getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < MIN_SECRET_BYTES) {
                throw new IllegalStateException(
                        "JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long."
                );
            }
            return keyBytes;
        }
        byte[] generated = new byte[MIN_SECRET_BYTES];
        new SecureRandom().nextBytes(generated);
        logger.warn("JWT_SECRET is not configured; using an ephemeral signing key. "
                + "Tokens will become invalid after server restart. Set JWT_SECRET in production.");
        return generated;
    }
}
