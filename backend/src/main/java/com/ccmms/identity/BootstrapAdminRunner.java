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
            if (userRepository.countByRole(Role.ADMIN) == 0) {
                log.warn("No administrator account exists. Set BOOTSTRAP_ADMIN_USERNAME and "
                        + "BOOTSTRAP_ADMIN_PASSWORD for one startup to create the first administrator.");
            }
            return;
        }
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        var existingUser = userRepository.findByUsernameIgnoreCase(normalized);
        if (existingUser.isPresent() && existingUser.get().getRole() != Role.ADMIN) {
            throw new IllegalStateException(
                    "Bootstrap administrator username already belongs to a non-administrator account");
        }
        if (existingUser.isPresent()) {
            return;
        }
        if (!PasswordSupport.isStrong(password)) {
            throw new IllegalStateException(
                    "Bootstrap administrator password must be 10-100 characters and include letters and digits");
        }
        String name = fullName == null || fullName.isBlank() ? "CCMMS Administrator" : fullName.trim();
        userRepository.save(new AppUser(
                normalized, passwordEncoder.encode(password), name, null, Role.ADMIN, true, false));
        log.info("Created bootstrap administrator account '{}'", normalized);
    }
}
