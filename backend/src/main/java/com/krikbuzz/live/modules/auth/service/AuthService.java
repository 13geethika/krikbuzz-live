package com.krikbuzz.live.modules.auth.service;

import com.krikbuzz.live.modules.auth.dto.AuthResponse;
import com.krikbuzz.live.modules.auth.dto.LoginRequest;
import com.krikbuzz.live.modules.auth.dto.SignupRequest;
import com.krikbuzz.live.modules.auth.dto.UserResponse;
import com.krikbuzz.live.modules.auth.entity.AppUser;
import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import com.krikbuzz.live.modules.auth.entity.UserRole;
import com.krikbuzz.live.modules.auth.exception.EmailAlreadyExistsException;
import com.krikbuzz.live.modules.auth.exception.InvalidCredentialsException;
import com.krikbuzz.live.modules.auth.repository.AppUserRepository;
import com.krikbuzz.live.modules.predictions.repository.FanParticipantRepository;
import com.krikbuzz.live.modules.auth.security.AuthenticatedUser;
import com.krikbuzz.live.modules.auth.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final AppUserRepository userRepository;
    private final FanParticipantRepository participantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyPasswordHash;

    public AuthService(
            AppUserRepository userRepository,
            FanParticipantRepository participantRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.participantRepository = participantRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-timing-equalizer-password");
    }

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        String displayName = request.name().strip();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException();
        }
        AppUser user = createUser(normalizedEmail, request.password(), displayName, UserRole.FAN);
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, toUserResponse(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        Optional<AppUser> found = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }
        AppUser user = found.get();
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, toUserResponse(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(AuthenticatedUser principal) {
        AppUser user = userRepository.findById(principal.id())
                .orElseThrow(() -> new InvalidCredentialsException("Session is no longer valid."));
        return toUserResponse(user);
    }

    @Transactional
    public boolean ensureAdminUser(String email, String password, String name) {
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return false;
        }
        createUser(normalizedEmail, password, name.strip(), UserRole.ADMIN);
        return true;
    }

    private AppUser createUser(String email, String rawPassword, String displayName, UserRole role) {
        String participantId = "user-" + UUID.randomUUID();
        FanParticipant participant = participantRepository.saveAndFlush(
                new FanParticipant(participantId, displayName)
        );
        try {
            return userRepository.saveAndFlush(new AppUser(
                    email,
                    passwordEncoder.encode(rawPassword),
                    displayName,
                    role,
                    participant
            ));
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyExistsException();
        }
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private UserResponse toUserResponse(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole(),
                user.getParticipant().getParticipantId(),
                user.getCreatedAt()
        );
    }
}
