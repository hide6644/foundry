package dev.foundry.service;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.io.ImportedUserRow;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserImportRowSaver {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public UserImportRowSaver(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveImportedUser(ImportedUserRow row) {
        Role userRole = roleRepository.findById(Role.USER)
                .orElseThrow(() -> new IllegalStateException("Required role ROLE_USER not found"));

        String normalizedUsername = User.normalizeUsername(row.username());
        String normalizedEmail = row.email().trim().toLowerCase(Locale.ROOT);

        User user = new User(
                normalizedUsername,
                passwordEncoder.encode(row.password()),
                row.firstName().trim(),
                row.lastName() == null ? null : row.lastName().trim(),
                normalizedEmail
        );
        user.setEnabled(true);
        user.setAccountLocked(false);
        user.setCredentialsExpiredDate(
                Instant.now().plus(appProperties.security().credentialsExpiredDays(), ChronoUnit.DAYS)
        );
        user.addRole(userRole);
        userRepository.saveAndFlush(user);
    }
}
