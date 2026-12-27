package dev.foundry.service;

import dev.foundry.config.AppProperties;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.dto.request.PasswordChangeRequest;
import dev.foundry.dto.request.PasswordRecoveryRequest;
import dev.foundry.dto.request.PasswordResetRequest;
import dev.foundry.dto.request.SignupRequest;
import dev.foundry.dto.request.SignupVerifyRequest;
import dev.foundry.dto.response.AuthUserResponse;
import dev.foundry.dto.response.FieldErrorDetail;
import dev.foundry.exception.ApiValidationException;
import dev.foundry.exception.InvalidPasswordException;
import dev.foundry.mail.MailService;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.AuthTokenService;
import dev.foundry.security.FoundryUserDetails;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;
    private final MailService mailService;
    private final MessageSource messageSource;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthTokenService authTokenService,
            MailService mailService,
            MessageSource messageSource,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
        this.mailService = mailService;
        this.messageSource = messageSource;
        this.appProperties = appProperties;
    }

    @Transactional
    public void signup(SignupRequest request, Locale locale) {
        String normalizedUsername = User.normalizeUsername(request.username());
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        List<FieldErrorDetail> duplicates = new ArrayList<>();
        String uniqueMessage = messageSource.getMessage(
                "errors.validation",
                null,
                "Validation failed.",
                locale
        );
        String alreadyInUse = messageSource.getMessage("errors.unique", null, "already in use", locale);

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            duplicates.add(new FieldErrorDetail("username", "UNIQUE_KEY", alreadyInUse));
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            duplicates.add(new FieldErrorDetail("email", "UNIQUE_KEY", alreadyInUse));
        }
        if (!duplicates.isEmpty()) {
            throw new ApiValidationException(uniqueMessage, duplicates);
        }

        Role userRole = roleRepository.findById(Role.USER)
                .orElseThrow(() -> new IllegalStateException("Required role ROLE_USER not found"));

        User user = new User(
                normalizedUsername,
                passwordEncoder.encode(request.password()),
                request.firstName().trim(),
                trimToNull(request.lastName()),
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
        user = userRepository.save(user);

        String rawToken = authTokenService.issueToken(user, AuthTokenType.SIGNUP);
        mailService.sendSignupVerificationMail(user, rawToken, locale);
    }

    @Transactional
    public FoundryUserDetails verifySignup(SignupVerifyRequest request) {
        User user = authTokenService.consumeToken(request.username(), request.token(), AuthTokenType.SIGNUP);
        user.setEnabled(true);
        user = userRepository.save(user);
        return FoundryUserDetails.from(user);
    }

    @Transactional
    public void requestPasswordRecovery(PasswordRecoveryRequest request, Locale locale) {
        String normalizedUsername = User.normalizeUsername(request.username());
        if (normalizedUsername == null || normalizedUsername.isEmpty()) {
            return;
        }
        userRepository.findByUsernameIgnoreCase(normalizedUsername).ifPresentOrElse(
                user -> {
                    String rawToken = authTokenService.issueToken(user, AuthTokenType.PASSWORD_RESET);
                    mailService.sendPasswordRecoveryMail(user, rawToken, locale);
                },
                () -> log.debug("Password recovery requested for non-existent user: {}", normalizedUsername)
        );
    }

    @Transactional(readOnly = true)
    public void validatePasswordResetToken(String username, String token) {
        authTokenService.validateToken(username, token, AuthTokenType.PASSWORD_RESET);
    }

    @Transactional
    public void resetPassword(PasswordResetRequest request, Locale locale) {
        User user = authTokenService.consumeToken(request.username(), request.token(), AuthTokenType.PASSWORD_RESET);
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setEnabled(true);
        user = userRepository.save(user);
        mailService.sendPasswordUpdatedMail(user, locale);
    }

    @Transactional
    public void changePassword(Long currentUserId, PasswordChangeRequest request) {
        User user = userRepository.findByIdAndDeletedAtIsNull(currentUserId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + currentUserId));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new InvalidPasswordException("passwordForm.invalidPassword");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getCurrentUser(Long userId) {
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));
        return AuthUserResponse.from(user);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
