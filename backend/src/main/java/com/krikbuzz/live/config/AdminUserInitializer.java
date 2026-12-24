package com.krikbuzz.live.config;

import com.krikbuzz.live.modules.auth.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class AdminUserInitializer implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminUserInitializer.class);

    private final AuthService authService;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    public AdminUserInitializer(
            AuthService authService,
            @Value("${app.auth.admin.email:}") String adminEmail,
            @Value("${app.auth.admin.password:}") String adminPassword,
            @Value("${app.auth.admin.name:Match Admin}") String adminName
    ) {
        this.authService = authService;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {
            logger.info("No ADMIN_EMAIL/ADMIN_PASSWORD configured; skipping admin user bootstrap.");
            return;
        }
        if (adminPassword.length() < 8) {
            logger.warn("ADMIN_PASSWORD must be at least 8 characters; skipping admin user bootstrap.");
            return;
        }
        if (adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            logger.warn("ADMIN_PASSWORD exceeds BCrypt's 72-byte limit; skipping admin user bootstrap.");
            return;
        }
        String safeName = (adminName == null || adminName.isBlank()) ? "Match Admin" : adminName.strip();
        if (safeName.length() > 80) {
            safeName = safeName.substring(0, 80);
        }
        boolean created = authService.ensureAdminUser(adminEmail, adminPassword, safeName);
        if (created) {
            logger.info("Bootstrapped admin account for {}.", adminEmail.strip());
        }
    }
}
