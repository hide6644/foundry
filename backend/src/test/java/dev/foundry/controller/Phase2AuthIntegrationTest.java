package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class Phase2AuthIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([^\\s&]+)");

    private static final GreenMail greenMail = new GreenMail(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    static {
        greenMail.start();
    }

    @AfterAll
    static void stopMailServer() {
        greenMail.stop();
    }

    @DynamicPropertySource
    static void mailProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> greenMail.getSmtp().getPort());
    }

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
        CookieJar jar = new CookieJar();
        String csrf = fetchCsrf(jar);

        MockHttpServletResponse loginResponse = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"administrator\",\"rememberMe\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"))
                .andExpect(jsonPath("$.roles[0]").value(Role.ADMIN))
                .andReturn()
                .getResponse();
        jar.update(loginResponse);

        assertThat(jar.get("REMEMBER_ME")).isNotNull();
        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .contains("administrator");

        mockMvc.perform(jar.apply(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"))
                .andExpect(jsonPath("$.email").value("admin@foo.bar"));

        MockHttpServletResponse logoutResponse = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/logout")))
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

        CookieJar jar = new CookieJar();
        String csrf = fetchCsrf(jar);

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"disabledusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"lockedusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"accexpusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_EXPIRED"));

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"credexpusr\",\"password\":\"Pass1234!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENTIALS_EXPIRED"));

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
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
            CookieJar jar = new CookieJar();
            String csrf = fetchCsrf(jar);
            mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"locktestusr\",\"password\":\"wrongpass\",\"rememberMe\":false}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        }

        CookieJar successJar = new CookieJar();
        String successCsrf = fetchCsrf(successJar);
        mockMvc.perform(applyCsrf(successJar, successCsrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locktestusr\",\"password\":\"ValidPass123\",\"rememberMe\":false}"))
                .andExpect(status().isOk());

        // Now 5 consecutive failures across fresh sessions must lock the account
        for (int i = 0; i < 5; i++) {
            CookieJar jar = new CookieJar();
            String csrf = fetchCsrf(jar);
            mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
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

        CookieJar afterLockJar = new CookieJar();
        String afterLockCsrf = fetchCsrf(afterLockJar);
        mockMvc.perform(applyCsrf(afterLockJar, afterLockCsrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locktestusr\",\"password\":\"ValidPass123\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // REF-03: Once locked_until expires, user can log in again without admin unlock
        User lockedUser = userRepository.findByUsername("locktestusr").orElseThrow();
        lockedUser.setLockedUntil(Instant.now().minusSeconds(1));
        userRepository.saveAndFlush(lockedUser);

        CookieJar recoveredJar = new CookieJar();
        String recoveredCsrf = fetchCsrf(recoveredJar);
        mockMvc.perform(applyCsrf(recoveredJar, recoveredCsrf, post("/api/auth/login"))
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
        CookieJar jar = new CookieJar();
        String csrf = fetchCsrf(jar);

        // Duplicate username / email rejected
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup"))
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

        // REF-02 & REF-04: Weak password and disallowed username symbols rejected
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup"))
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

        // Valid signup creates disabled user with no default credentials expiry (REF-01) and sends email
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup"))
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

        // REF-04: 32-character username is accepted
        String maxLenUsername = "valid_user.name-1234567890123456";
        assertThat(maxLenUsername).hasSize(32);
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup"))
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

        // MIG-01: Empty / blank token MUST be rejected
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Valid verification activates account and establishes authenticated session
        MockHttpServletResponse verifyResponse = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup/verify"))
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
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/signup/verify"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newsignup1\",\"token\":\"" + token + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void passwordRecoveryAndResetPreventEnumerationEnforceSingleUseAndSendEmails() throws Exception {
        createUser("resetuser1", "OldPass123", true, false, null, null);
        CookieJar jar = new CookieJar();
        String csrf = fetchCsrf(jar);

        // Non-existent user returns 202 with identical response and sends no email
        MockHttpServletResponse unknownRes = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/password-recovery"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nonexistent\"}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse();
        assertThat(greenMail.waitForIncomingEmail(200, 1)).isFalse();
        assertThat(greenMail.getReceivedMessages()).isEmpty();

        MockHttpServletResponse knownRes = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/password-recovery"))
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

        // MIG-03: PasswordResetRequest works without currentPassword
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/password-reset"))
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

        assertThat(greenMail.waitForIncomingEmail(5000, 2)).isTrue();
        assertThat(greenMail.getReceivedMessages()).hasSize(2);

        // Token cannot be reused
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/password-reset"))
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
        mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"resetuser1\",\"password\":\"NewStrongPassword456!\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("resetuser1"));
    }

    @Test
    void authenticatedPasswordChangeValidatesCurrentPasswordLocalizesErrorsAndAuditsUser() throws Exception {
        createUser("chgpassusr", "InitialPass1", true, false, null, null);
        CookieJar jar = new CookieJar();
        String csrf = fetchCsrf(jar);

        MockHttpServletResponse loginRes = mockMvc.perform(applyCsrf(jar, csrf, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"chgpassusr\",\"password\":\"InitialPass1\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        jar.update(loginRes);

        // Wrong current password rejected
        mockMvc.perform(applyCsrf(jar, csrf, put("/api/me/password"))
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

        // Confirm password mismatch localized in Japanese (MIG-04 fixed)
        mockMvc.perform(applyCsrf(jar, csrf, put("/api/me/password"))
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
        mockMvc.perform(applyCsrf(jar, csrf, put("/api/me/password"))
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

        // Verify login succeeds with new password
        CookieJar reloginJar = new CookieJar();
        String reloginCsrf = fetchCsrf(reloginJar);
        mockMvc.perform(applyCsrf(reloginJar, reloginCsrf, post("/api/auth/login"))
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

    private String fetchCsrf(CookieJar jar) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(jar.apply(get("/api/auth/csrf")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        jar.update(response);
        Cookie xsrf = jar.get("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        return xsrf.getValue();
    }

    private MockHttpServletRequestBuilder applyCsrf(CookieJar jar, String csrf, MockHttpServletRequestBuilder builder) {
        return jar.apply(builder).header("X-XSRF-TOKEN", csrf);
    }

    private String extractToken(String mailBody) {
        Matcher matcher = TOKEN_PATTERN.matcher(mailBody);
        assertThat(matcher.find()).as("Expected token query param in mail body: %s", mailBody).isTrue();
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }

    private static final class CookieJar {
        private final Map<String, Cookie> cookies = new LinkedHashMap<>();

        void update(MockHttpServletResponse response) {
            Cookie[] responseCookies = response.getCookies();
            if (responseCookies == null) {
                return;
            }
            for (Cookie cookie : responseCookies) {
                if (cookie.getMaxAge() == 0) {
                    cookies.remove(cookie.getName());
                } else {
                    cookies.put(cookie.getName(), cookie);
                }
            }
        }

        Cookie get(String name) {
            return cookies.get(name);
        }

        MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder builder) {
            if (!cookies.isEmpty()) {
                builder.cookie(cookies.values().toArray(Cookie[]::new));
            }
            return builder;
        }
    }
}
