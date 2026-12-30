package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.support.GreenMailTestSupport;
import dev.foundry.support.MockMvcSessionClient;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.mail.internet.MimeMessage;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import({PostgresTestContainerConfig.class, GreenMailTestSupport.class})
@ActiveProfiles("test")
class Phase2AuthIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([^\\s&]+)");

    private static final GreenMail greenMail = GreenMailTestSupport.greenMail();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ActiveUserTracker activeUserTracker;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        Set<String> failureKeys = redisTemplate.keys("auth:login-fail:*");
        if (failureKeys != null && !failureKeys.isEmpty()) {
            redisTemplate.delete(failureKeys);
        }
        redisTemplate.delete(ActiveUserTracker.ACTIVE_USERS_KEY);
    }

    @Test
    void unauthenticatedAndCsrfRequestsReturnStructuredJsonErrors() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"administrator\",\"rememberMe\":false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    void loginPersistsSessionInRedisTracksActiveUserSupportsRememberMeAndLogout() throws Exception {
        MockMvcSessionClient jar = new MockMvcSessionClient();
        jar.fetchCsrf(mockMvc);

        MockHttpServletResponse loginResponse = mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"administrator\",\"rememberMe\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"))
                .andExpect(jsonPath("$.roles[0]").value(Role.ADMIN))
                .andReturn()
                .getResponse();
        jar.update(loginResponse);

        assertThat(jar.getCookie("REMEMBER_ME")).isNotNull();
        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .contains("administrator");

        mockMvc.perform(jar.apply(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"))
                .andExpect(jsonPath("$.email").value("admin@foo.bar"));

        MockHttpServletResponse logoutResponse = mockMvc.perform(jar.applyWithCsrf(post("/api/auth/logout")))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse();
        jar.update(logoutResponse);

        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .doesNotContain("administrator");

        mockMvc.perform(jar.apply(get("/api/auth/me")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void authenticationFailureStatesReturnDistinctErrorCodes() throws Exception {
        createUser("disabledusr", "Pass1234!", false, false, null, null);
        createUser("lockedusr", "Pass1234!", true, true, null, null);
        createUser("accexpusr", "Pass1234!", true, false, Instant.now().minus(1, ChronoUnit.DAYS), null);
        createUser("credexpusr", "Pass1234!", true, false, null, Instant.now().minus(1, ChronoUnit.DAYS));

        MockMvcSessionClient jar = new MockMvcSessionClient();
        jar.fetchCsrf(mockMvc);

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"disabledusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"lockedusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"accexpusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_EXPIRED"));

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"credexpusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENTIALS_EXPIRED"));

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"wrong-pass\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void redisLockoutPersistsAcrossSeparateSessionsAndClearsOnSuccess() throws Exception {
        createUser("locktestusr", "ValidPass123", true, false, null, null);

        // 4 failures in separate sessions, then a success should clear the counter
        for (int i = 0; i < 4; i++) {
            MockMvcSessionClient jar = new MockMvcSessionClient();
            jar.fetchCsrf(mockMvc);
            mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"locktestusr\",\"password\":\"wrongpass\",\"rememberMe\":false}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        }

        MockMvcSessionClient successJar = new MockMvcSessionClient();
        successJar.fetchCsrf(mockMvc);
        mockMvc.perform(successJar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locktestusr\",\"password\":\"ValidPass123\",\"rememberMe\":false}"))
                .andExpect(status().isOk());

        // Now 5 consecutive failures across fresh sessions must lock the account
        for (int i = 0; i < 5; i++) {
            MockMvcSessionClient jar = new MockMvcSessionClient();
            jar.fetchCsrf(mockMvc);
            mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"locktestusr\",\"password\":\"wrongpass\",\"rememberMe\":false}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        }

        assertThat(userRepository.findByUsername("locktestusr")).get()
                .satisfies(locked -> {
                    assertThat(locked.isAccountLocked()).isFalse();
                    assertThat(locked.getLockedUntil()).isAfter(Instant.now());
                });

        MockMvcSessionClient afterLockJar = new MockMvcSessionClient();
        afterLockJar.fetchCsrf(mockMvc);
        mockMvc.perform(afterLockJar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locktestusr\",\"password\":\"ValidPass123\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Once locked_until expires, user can log in again without admin unlock
        User lockedUser = userRepository.findByUsername("locktestusr").orElseThrow();
        lockedUser.setLockedUntil(Instant.now().minusSeconds(1));
        userRepository.saveAndFlush(lockedUser);

        MockMvcSessionClient recoveredJar = new MockMvcSessionClient();
        recoveredJar.fetchCsrf(mockMvc);
        mockMvc.perform(recoveredJar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locktestusr\",\"password\":\"ValidPass123\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("locktestusr"))
                .andExpect(jsonPath("$.lockedUntil").doesNotExist());

        assertThat(userRepository.findByUsername("locktestusr")).get()
                .extracting(User::getLockedUntil)
                .isNull();
    }

    @Test
    void signupVerifyAutoLogsInRejectsEmptyTokenAndPreventsReuse() throws Exception {
        MockMvcSessionClient jar = new MockMvcSessionClient();
        jar.fetchCsrf(mockMvc);

        // Duplicate username / email rejected
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "administrator",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Dup",
                                  "email": "admin@foo.bar"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));

        // Weak password and disallowed username symbols rejected
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "bad!user",
                                  "password": "Password123",
                                  "confirmPassword": "Password123",
                                  "firstName": "Bad",
                                  "email": "baduser@example.com"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[*].field", org.hamcrest.Matchers.hasItems("username", "password")));

        // Valid signup creates disabled user with no default credentials expiry and sends email
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "NewSignup1",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Taro",
                                  "lastName": "Yamada",
                                  "email": "newsignup1@example.com"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").isNotEmpty());

        User saved = userRepository.findByUsername("newsignup1").orElseThrow();
        assertThat(saved.isEnabled()).isFalse();
        assertThat(saved.getCredentialsExpiredDate()).isNull();
        assertThat(saved.getRoles()).extracting(Role::getName).containsExactly(Role.USER);

        // 32-character username is accepted
        String maxLenUsername = "valid_user.name-1234567890123456";
        assertThat(maxLenUsername).hasSize(32);
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Max",
                                  "email": "maxlen32@example.com"
                                }
                                """.formatted(maxLenUsername)))
                .andExpect(status().isCreated());
        assertThat(userRepository.findByUsername(maxLenUsername)).isPresent();

        assertThat(greenMail.waitForIncomingEmail(5000, 2)).isTrue();
        MimeMessage[] emails = greenMail.getReceivedMessages();
        assertThat(emails).hasSize(2);
        String body = java.util.Arrays.stream(emails)
                .filter(m -> {
                    try {
                        return m.getAllRecipients()[0].toString().contains("newsignup1@example.com");
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst()
                .orElseThrow()
                .getContent()
                .toString();
        String token = extractToken(body);
        assertThat(token).matches("^[A-Za-z0-9_-]{43}$");

        // Empty / blank token MUST be rejected
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Valid verification activates account and establishes authenticated session
        MockHttpServletResponse verifyResponse = mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"" + token + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("newsignup1"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andReturn()
                .getResponse();
        jar.update(verifyResponse);

        mockMvc.perform(jar.apply(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("newsignup1"));

        // Reuse of same token MUST fail
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"" + token + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void passwordRecoveryAndResetPreventEnumerationEnforceSingleUseAndSendEmails() throws Exception {
        createUser("resetuser1", "OldPass123", true, false, null, Instant.now().minus(1, ChronoUnit.DAYS));
        MockMvcSessionClient jar = new MockMvcSessionClient();
        jar.fetchCsrf(mockMvc);

        // Non-existent user returns 202 with identical response and sends no email
        MockHttpServletResponse unknownRes = mockMvc.perform(jar.applyWithCsrf(post("/api/auth/password-recovery"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nonexistent\"}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse();
        assertThat(greenMail.waitForIncomingEmail(200, 1)).isFalse();
        assertThat(greenMail.getReceivedMessages()).isEmpty();

        MockHttpServletResponse knownRes = mockMvc.perform(jar.applyWithCsrf(post("/api/auth/password-recovery"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"resetuser1\"}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse();
        assertThat(knownRes.getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo(unknownRes.getContentAsString(StandardCharsets.UTF_8));

        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage[] emails = greenMail.getReceivedMessages();
        assertThat(emails).hasSize(1);
        String token = extractToken(emails[0].getContent().toString());

        mockMvc.perform(get("/api/auth/password-reset/validate")
                        .param("username", "resetuser1")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mockMvc.perform(get("/api/auth/password-reset/validate")
                        .param("username", "resetuser1")
                        .param("token", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        // PasswordResetRequest works without currentPassword and clears expired credentialsExpiredDate
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "resetuser1",
                                  "token": "%s",
                                  "newPassword": "NewStrongPassword456!",
                                  "confirmPassword": "NewStrongPassword456!"
                                }
                                """.formatted(token)))
                .andExpect(status().isOk());

        assertThat(userRepository.findByUsername("resetuser1")).get()
                .extracting(User::getCredentialsExpiredDate)
                .isNull();

        assertThat(greenMail.waitForIncomingEmail(5000, 2)).isTrue();
        assertThat(greenMail.getReceivedMessages()).hasSize(2);

        // Token cannot be reused
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "resetuser1",
                                  "token": "%s",
                                  "newPassword": "AnotherStrongPass789!",
                                  "confirmPassword": "AnotherStrongPass789!"
                                }
                                """.formatted(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        // New password works for login
        mockMvc.perform(jar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"resetuser1\",\"password\":\"NewStrongPassword456!\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("resetuser1"));
    }

    @Test
    void authenticatedPasswordChangeValidatesCurrentPasswordLocalizesErrorsAndAuditsUser() throws Exception {
        createUser("chgpassusr", "InitialPass1", true, false, null, null);
        MockMvcSessionClient jar = MockMvcSessionClient.login(mockMvc, "chgpassusr", "InitialPass1");

        // Wrong current password rejected
        mockMvc.perform(jar.applyWithCsrf(put("/api/me/password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "WrongPassword!",
                                  "newPassword": "UpdatedStrongPass2!",
                                  "confirmPassword": "UpdatedStrongPass2!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));

        // Confirm password mismatch localized in Japanese
        mockMvc.perform(jar.applyWithCsrf(put("/api/me/password"))
                        .header("Accept-Language", "ja")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "InitialPass1",
                                  "newPassword": "UpdatedStrongPass2!",
                                  "confirmPassword": "MismatchValue!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("confirmPassword"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("パスワードと同じ文字を入力してください。"));

        // Valid password change sends no email and records auditor as logged-in username
        mockMvc.perform(jar.applyWithCsrf(put("/api/me/password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "InitialPass1",
                                  "newPassword": "UpdatedStrongPass2!",
                                  "confirmPassword": "UpdatedStrongPass2!"
                                }
                                """))
                .andExpect(status().isOk());

        assertThat(greenMail.waitForIncomingEmail(200, 1)).isFalse();
        assertThat(greenMail.getReceivedMessages()).isEmpty();
        User updated = userRepository.findByUsername("chgpassusr").orElseThrow();
        assertThat(updated.getUpdateUser()).isEqualTo("chgpassusr");

        // Unknown API endpoint returns 404 NOT_FOUND instead of 500 INTERNAL_ERROR
        mockMvc.perform(jar.apply(get("/api/non-existent-endpoint")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // Verify login succeeds with new password
        MockMvcSessionClient reloginJar = new MockMvcSessionClient();
        reloginJar.fetchCsrf(mockMvc);
        mockMvc.perform(reloginJar.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"chgpassusr\",\"password\":\"UpdatedStrongPass2!\",\"rememberMe\":false}"))
                .andExpect(status().isOk());
    }

    private User createUser(
            String username,
            String rawPassword,
            boolean enabled,
            boolean locked,
            Instant accountExpiredDate,
            Instant credentialsExpiredDate
    ) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            Role role = roleRepository.findById(Role.USER).orElseThrow();
            User user = new User(username, passwordEncoder.encode(rawPassword), "Test", "User", username + "@example.com");
            user.setEnabled(enabled);
            user.setAccountLocked(locked);
            user.setAccountExpiredDate(accountExpiredDate);
            user.setCredentialsExpiredDate(credentialsExpiredDate);
            user.addRole(role);
            return userRepository.saveAndFlush(user);
        });
    }

    private String extractToken(String mailBody) {
        Matcher matcher = TOKEN_PATTERN.matcher(mailBody);
        assertThat(matcher.find()).as("Expected token query param in mail body: %s", mailBody).isTrue();
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }
}
