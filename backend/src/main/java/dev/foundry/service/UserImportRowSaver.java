package dev.foundry.service;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.io.ImportedUserRow;
import dev.foundry.mail.MailService;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.AuthTokenService;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserImportRowSaver {

    private static final int PLACEHOLDER_PASSWORD_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;
    private final MailService mailService;
    private final AppProperties appProperties;

    public UserImportRowSaver(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthTokenService authTokenService,
            MailService mailService,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
        this.mailService = mailService;
        this.appProperties = appProperties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveImportedUser(ImportedUserRow row, Locale locale) {
        Role userRole = roleRepository.findById(Role.USER)
                .orElseThrow(() -> new IllegalStateException("Required role ROLE_USER not found"));

        String normalizedUsername = User.normalizeUsername(row.username());
        String normalizedEmail = row.email().trim().toLowerCase(Locale.ROOT);

        User user = new User(
                normalizedUsername,
                passwordEncoder.encode(generatePlaceholderPassword()),
                row.firstName().trim(),
                row.lastName() == null ? null : row.lastName().trim(),
                normalizedEmail
        );
        user.setEnabled(false);
        user.setAccountLocked(false);
        int credentialsExpiredDays = appProperties.security().credentialsExpiredDays();
        if (credentialsExpiredDays > 0) {
            user.setCredentialsExpiredDate(
                    Instant.now().plus(credentialsExpiredDays, ChronoUnit.DAYS)
            );
        } else {
            user.setCredentialsExpiredDate(null);
        }
        user.addRole(userRole);
        user = userRepository.saveAndFlush(user);

        String rawToken = authTokenService.issueToken(user, AuthTokenType.PASSWORD_RESET);
        mailService.sendImportedUserInvitationMail(user, rawToken, locale);
    }

    private String generatePlaceholderPassword() {
        byte[] bytes = new byte[PLACEHOLDER_PASSWORD_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
