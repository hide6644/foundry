package dev.foundry.service;

import dev.foundry.domain.AuthToken;
import dev.foundry.domain.AuthTokenType;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.dto.request.AdminUserCreateRequest;
import dev.foundry.dto.request.AdminUserUpdateRequest;
import dev.foundry.dto.response.AuthUserResponse;
import dev.foundry.dto.response.BulkDeleteUsersResponse;
import dev.foundry.dto.response.FieldErrorDetail;
import dev.foundry.dto.response.PagedResponse;
import dev.foundry.dto.response.UserSummaryResponse;
import dev.foundry.exception.ApiValidationException;
import dev.foundry.exception.OptimisticLockConflictException;
import dev.foundry.exception.ResourceNotFoundException;
import dev.foundry.mail.MailService;
import dev.foundry.repository.AuthTokenRepository;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.repository.UserSpecifications;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.security.AuthTokenService;
import dev.foundry.security.LoginLockoutService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "username", "email", "firstName", "lastName", "enabled", "accountLocked"
    );

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuthTokenRepository authTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;
    private final MailService mailService;
    private final LoginLockoutService loginLockoutService;
    private final ActiveUserTracker activeUserTracker;
    private final PersistentTokenRepository persistentTokenRepository;
    private final MessageSource messageSource;

    public AdminUserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            AuthTokenRepository authTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthTokenService authTokenService,
            MailService mailService,
            LoginLockoutService loginLockoutService,
            ActiveUserTracker activeUserTracker,
            PersistentTokenRepository persistentTokenRepository,
            MessageSource messageSource
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.authTokenRepository = authTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
        this.mailService = mailService;
        this.loginLockoutService = loginLockoutService;
        this.activeUserTracker = activeUserTracker;
        this.persistentTokenRepository = persistentTokenRepository;
        this.messageSource = messageSource;
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserSummaryResponse> searchUsers(
            String username,
            String email,
            int page,
            int size,
            String sort
    ) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, parseSort(sort));

        Page<User> result = userRepository.findAll(UserSpecifications.withFilters(username, email), pageable);
        List<UserSummaryResponse> items = result.getContent().stream()
                .map(UserSummaryResponse::from)
                .toList();

        return new PagedResponse<>(
                items,
                safePage,
                safeSize,
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getUser(Long id) {
        User user = userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("errors.notFound"));
        return AuthUserResponse.from(user);
    }

    @Transactional
    public AuthUserResponse createUser(AdminUserCreateRequest request, Locale locale) {
        String normalizedUsername = User.normalizeUsername(request.username());
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        List<FieldErrorDetail> fieldErrors = new ArrayList<>();
        String alreadyInUse = messageSource.getMessage("errors.unique", null, "already in use", locale);

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            fieldErrors.add(new FieldErrorDetail("username", "UNIQUE_KEY", alreadyInUse));
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            fieldErrors.add(new FieldErrorDetail("email", "UNIQUE_KEY", alreadyInUse));
        }
        Set<Role> resolvedRoles = resolveRoles(request.roles(), fieldErrors, locale);
        if (!fieldErrors.isEmpty()) {
            String validationMessage = messageSource.getMessage("errors.validation", null, "Validation failed.", locale);
            throw new ApiValidationException(validationMessage, fieldErrors);
        }

        User user = new User(
                normalizedUsername,
                passwordEncoder.encode(request.password()),
                request.firstName().trim(),
                trimToNull(request.lastName()),
                normalizedEmail
        );
        user.setEnabled(request.enabled());
        user.setAccountLocked(request.accountLocked());
        user.setAccountExpiredDate(request.accountExpiredDate());
        user.setCredentialsExpiredDate(request.credentialsExpiredDate());
        user.replaceRoles(resolvedRoles);
        user = userRepository.saveAndFlush(user);

        String rawToken = authTokenService.issueToken(user, AuthTokenType.PASSWORD_RESET);
        mailService.sendAdminCreatedUserMail(user, rawToken, locale);
        return AuthUserResponse.from(user);
    }

    @Transactional
    public User updateUser(Long id, AdminUserUpdateRequest request, Locale locale) {
        User user = userRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("errors.notFound"));

        if (!Objects.equals(user.getVersion(), request.version())) {
            throw new OptimisticLockConflictException("errors.conflict");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        List<FieldErrorDetail> fieldErrors = new ArrayList<>();
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            String alreadyInUse = messageSource.getMessage("errors.unique", null, "already in use", locale);
            fieldErrors.add(new FieldErrorDetail("email", "UNIQUE_KEY", alreadyInUse));
        }
        Set<Role> resolvedRoles = resolveRoles(request.roles(), fieldErrors, locale);
        if (!fieldErrors.isEmpty()) {
            String validationMessage = messageSource.getMessage("errors.validation", null, "Validation failed.", locale);
            throw new ApiValidationException(validationMessage, fieldErrors);
        }

        boolean wasLocked = user.isAccountLocked() || user.getLockedUntil() != null;
        user.setFirstName(request.firstName().trim());
        user.setLastName(trimToNull(request.lastName()));
        user.setEmail(normalizedEmail);
        user.setEnabled(request.enabled());
        user.setAccountLocked(request.accountLocked());
        if (!request.accountLocked()) {
            user.setLockedUntil(null);
        }
        user.setAccountExpiredDate(request.accountExpiredDate());
        user.setCredentialsExpiredDate(request.credentialsExpiredDate());
        user.replaceRoles(resolvedRoles);

        User saved = userRepository.saveAndFlush(user);
        if (wasLocked && !saved.isAccountLocked()) {
            loginLockoutService.clearFailures(saved.getUsername());
        }
        return saved;
    }

    @Transactional
    public BulkDeleteUsersResponse deleteUsers(List<Long> userIds, Long currentUserId) {
        Set<Long> uniqueIds = new LinkedHashSet<>(userIds);
        List<User> targets = userRepository.findAllByIdInAndDeletedAtIsNull(uniqueIds);
        boolean selfDeleted = targets.stream().anyMatch(user -> Objects.equals(user.getId(), currentUserId));

        if (!targets.isEmpty()) {
            Instant now = Instant.now();
            for (User target : targets) {
                target.markDeleted(now);
                for (AuthTokenType tokenType : AuthTokenType.values()) {
                    List<AuthToken> unusedTokens = authTokenRepository.findByUserIdAndTokenTypeAndUsedAtIsNull(
                            target.getId(),
                            tokenType
                    );
                    for (AuthToken token : unusedTokens) {
                        token.markUsed(now);
                    }
                }
            }
            userRepository.saveAll(targets);
            userRepository.flush();
            for (User target : targets) {
                activeUserTracker.removeUser(target.getId());
                persistentTokenRepository.removeUserTokens(target.getUsername());
            }
        }
        return new BulkDeleteUsersResponse(targets.size(), selfDeleted);
    }

    private Set<Role> resolveRoles(Set<String> roleNames, List<FieldErrorDetail> fieldErrors, Locale locale) {
        Set<Role> roles = roleRepository.findByNameIn(roleNames);
        if (roles.size() != roleNames.size()) {
            String roleNotFound = messageSource.getMessage(
                    "errors.roleNotFound",
                    null,
                    "Specified role does not exist.",
                    locale
            );
            fieldErrors.add(new FieldErrorDetail("roles", "ROLE_NOT_FOUND", roleNotFound));
        }
        return roles;
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.ASC, "username");
        }
        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        if (!ALLOWED_SORT_FIELDS.contains(property)) {
            property = "username";
        }
        Sort.Direction direction = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
