package com.ccmms.identity;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first administrator only when explicitly configured through
 * environment properties. No default credentials exist in code or config.
 */
@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String fullName;

    public BootstrapAdminRunner(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin-username:}") String username,
            @Value("${app.bootstrap.admin-password:}") String password,
            @Value("${app.bootstrap.admin-full-name:CCMMS Administrator}") String fullName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return;
        }
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(normalized)) {
            return;
        }
        if (password.length() < 10) {
            throw new IllegalStateException("Bootstrap administrator password must be at least 10 characters");
        }
        String name = fullName == null || fullName.isBlank() ? "CCMMS Administrator" : fullName.trim();
        userRepository.save(new AppUser(
                normalized, passwordEncoder.encode(password), name, null, Role.ADMIN, true, false));
        log.info("Created bootstrap administrator account '{}'", normalized);
    }
}
