package com.fashionapp.config;

import com.fashionapp.auth.entity.Role;
import com.fashionapp.auth.entity.User;
import com.fashionapp.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:}")
    private String adminUsername;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.admin.fullName:}")
    private String adminFullName;

    @Override
    public void run(String... args) {
        boolean adminSetupRequested = StringUtils.hasText(adminUsername)
                || StringUtils.hasText(adminEmail)
                || StringUtils.hasText(adminPassword);
        if (!adminSetupRequested) {
            log.warn("Admin bootstrap is disabled. Set DEFAULT_ADMIN_USERNAME, DEFAULT_ADMIN_EMAIL, and DEFAULT_ADMIN_PASSWORD to seed an initial admin.");
            return;
        }
        if (!StringUtils.hasText(adminUsername)
                || !StringUtils.hasText(adminEmail)
                || !StringUtils.hasText(adminPassword)) {
            throw new IllegalStateException(
                    "Set DEFAULT_ADMIN_USERNAME, DEFAULT_ADMIN_EMAIL, and DEFAULT_ADMIN_PASSWORD together to seed an initial admin."
            );
        }

        if (!userRepository.existsByUsername(adminUsername) && !userRepository.existsByEmail(adminEmail)) {
            User admin = User.builder()
                    .username(adminUsername)
                    .fullName(StringUtils.hasText(adminFullName) ? adminFullName : adminUsername)
                    .email(adminEmail)
                    .password(passwordEncoder.encode(adminPassword))
                    .role(Role.ADMIN)
                    .build();

            userRepository.save(admin);
            log.info("Seeded configured ADMIN account: {}.", adminUsername);
        } else {
            log.info("Configured ADMIN account already exists. Skipping admin initialization.");
        }
    }
}
