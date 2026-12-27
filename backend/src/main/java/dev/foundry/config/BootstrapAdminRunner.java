package dev.foundry.config;

import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminRunner(
            AppProperties appProperties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.Bootstrap bootstrap = appProperties.bootstrap();
        if (bootstrap == null
                || isBlank(bootstrap.adminUsername())
                || isBlank(bootstrap.adminPassword())) {
            return;
        }

        String normalizedUsername = User.normalizeUsername(bootstrap.adminUsername());
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            log.debug("Bootstrap admin user already exists: {}", normalizedUsername);
            return;
        }

        String email = isBlank(bootstrap.adminEmail())
                ? "admin@foundry.local"
                : bootstrap.adminEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("Bootstrap admin skipped because email already exists: {}", email);
            return;
        }

        Role adminRole = roleRepository.findById(Role.ADMIN)
                .orElseThrow(() -> new IllegalStateException("Required role ROLE_ADMIN not found"));

        User admin = new User(
                normalizedUsername,
                passwordEncoder.encode(bootstrap.adminPassword()),
                "Admin",
                null,
                email
        );
        admin.setEnabled(true);
        admin.setAccountLocked(false);
        admin.addRole(adminRole);
        userRepository.save(admin);
        log.info("Bootstrap admin user created: {}", normalizedUsername);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
