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
import dev.foundry.service.AdminSystemService;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class Phase3UserAndAdminIntegrationTest {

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

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        Set<String> failureKeys = redisTemplate.keys("auth:login-fail:*");
        if (failureKeys != null && !failureKeys.isEmpty()) {
            redisTemplate.delete(failureKeys);
        }
        redisTemplate.delete(ActiveUserTracker.ACTIVE_USERS_KEY);
        redisTemplate.delete(AdminSystemService.ROLES_CACHE_KEY);
    }

    @Test
    void regularUserCannotAccessAdminEndpointsOrEscalatePrivileges() throws Exception {
        User regular = createUser("p3regular", "Pass1234!", Role.USER);
        SessionClient client = login("p3regular", "Pass1234!");

        mockMvc.perform(client.apply(get("/api/admin/users")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(client.applyWithCsrf(post("/api/admin/users"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "hackuser",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Hack",
                                  "email": "hack@example.com",
                                  "roles": ["ROLE_ADMIN"]
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(client.apply(get("/api/admin/users/{id}", -1L)))
                .andExpect(status().isForbidden());

        mockMvc.perform(client.applyWithCsrf(put("/api/admin/users/{id}", regular.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Evil",
                                  "email": "p3regular@example.com",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_ADMIN"],
                                  "version": %d
                                }
                                """.formatted(regular.getVersion())))
                .andExpect(status().isForbidden());

        mockMvc.perform(client.applyWithCsrf(post("/api/admin/users/bulk-delete"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[" + regular.getId() + "]}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(client.apply(get("/api/admin/summary")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(client.apply(get("/api/admin/active-users")))
                .andExpect(status().isForbidden());

        mockMvc.perform(client.apply(get("/api/admin/roles")))
                .andExpect(status().isForbidden());

        mockMvc.perform(client.applyWithCsrf(post("/api/admin/reload")))
                .andExpect(status().isForbidden());

        // Attempting to sneak roles/accountLocked/enabled into PUT /api/me must NOT escalate privileges
        mockMvc.perform(client.applyWithCsrf(put("/api/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "RegularUpdated",
                                  "lastName": "Name",
                                  "email": "p3regular@example.com",
                                  "version": %d,
                                  "roles": ["ROLE_ADMIN"],
                                  "accountLocked": true,
                                  "enabled": false
                                }
                                """.formatted(regular.getVersion())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("RegularUpdated"))
                .andExpect(jsonPath("$.roles[0]").value(Role.USER))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.accountLocked").value(false));

        User reloaded = userRepository.findById(regular.getId()).orElseThrow();
        assertThat(reloaded.getRoles()).extracting(Role::getName).containsExactly(Role.USER);
        assertThat(reloaded.isEnabled()).isTrue();
        assertThat(reloaded.isAccountLocked()).isFalse();
    }

    @Test
    void selfProfileUpdateChecksUniquenessOptimisticLockAndUpdatesSessionAndActiveUsers() throws Exception {
        User user = createUser("p3selfusr", "Pass1234!", Role.USER);
        SessionClient client = login("p3selfusr", "Pass1234!");

        // Duplicate email of another user rejected
        mockMvc.perform(client.applyWithCsrf(put("/api/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Self",
                                  "email": "admin@foo.bar",
                                  "version": %d
                                }
                                """.formatted(user.getVersion())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("UNIQUE_KEY"));

        // Valid update succeeds and updates email + version + session + active-users
        mockMvc.perform(client.applyWithCsrf(put("/api/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "UpdatedSelf",
                                  "lastName": "Suzuki",
                                  "email": "p3self-new@example.com",
                                  "version": %d
                                }
                                """.formatted(user.getVersion())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("UpdatedSelf"))
                .andExpect(jsonPath("$.lastName").value("Suzuki"))
                .andExpect(jsonPath("$.email").value("p3self-new@example.com"))
                .andExpect(jsonPath("$.version").value(user.getVersion() + 1));

        mockMvc.perform(client.apply(get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("p3self-new@example.com"));

        assertThat(activeUserTracker.getActiveUsers())
                .filteredOn(entry -> "p3selfusr".equals(entry.username()))
                .extracting(ActiveUserTracker.ActiveUserEntry::email)
                .containsExactly("p3self-new@example.com");

        // Stale version returns 409 Conflict
        mockMvc.perform(client.applyWithCsrf(put("/api/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Stale",
                                  "email": "p3self-new@example.com",
                                  "version": %d
                                }
                                """.formatted(user.getVersion())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    void adminUserSearchCreateGetUpdateAndUnlockWorkProperly() throws Exception {
        createUser("p3srch01", "Pass1234!", Role.USER);
        createUser("p3srch02", "Pass1234!", Role.USER);
        createUser("p3srch03", "Pass1234!", Role.USER);
        createUser("p3srch04", "Pass1234!", Role.USER);
        createUser("p3srch05", "Pass1234!", Role.USER);
        createUser("p3srch06", "Pass1234!", Role.USER);

        SessionClient admin = login("administrator", "administrator");

        // Search & pagination (1-indexed, size 5, username asc)
        mockMvc.perform(admin.apply(get("/api/admin/users"))
                        .param("username", "p3srch")
                        .param("email", "@example.com")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].username").value("p3srch01"))
                .andExpect(jsonPath("$.items[4].username").value("p3srch05"));

        mockMvc.perform(admin.apply(get("/api/admin/users"))
                        .param("username", "p3srch")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].username").value("p3srch06"));

        // Admin creates a user -> 201 without password field + welcome mail sent
        String createBody = mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "p3created",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Created",
                                  "lastName": "User",
                                  "email": "p3created@example.com",
                                  "enabled": true,
                                  "accountLocked": true,
                                  "roles": ["ROLE_USER"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("p3created"))
                .andExpect(jsonPath("$.accountLocked").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        JsonNode createdJson = objectMapper.readTree(createBody);
        long createdId = createdJson.get("id").asLong();
        long initialVersion = createdJson.get("version").asLong();

        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage[] emails = greenMail.getReceivedMessages();
        assertThat(emails).hasSize(1);
        assertThat(emails[0].getContent().toString()).contains("/password-reset?username=p3created&token=");

        // Get detail (no password) and 404 for unknown
        mockMvc.perform(admin.apply(get("/api/admin/users/{id}", createdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdId))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(admin.apply(get("/api/admin/users/{id}", 999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // Unknown role rejected
        mockMvc.perform(admin.applyWithCsrf(put("/api/admin/users/{id}", createdId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Created",
                                  "email": "p3created@example.com",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_UNKNOWN"],
                                  "version": %d
                                }
                                """.formatted(initialVersion)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("roles"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("ROLE_NOT_FOUND"));

        // Unlock clears Redis failure counter and updates role
        redisTemplate.opsForValue().set("auth:login-fail:p3created", "4");
        mockMvc.perform(admin.applyWithCsrf(put("/api/admin/users/{id}", createdId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "UpdatedCreated",
                                  "lastName": "Tanaka",
                                  "email": "p3created@example.com",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_USER", "ROLE_ADMIN"],
                                  "version": %d
                                }
                                """.formatted(initialVersion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("UpdatedCreated"))
                .andExpect(jsonPath("$.accountLocked").value(false))
                .andExpect(jsonPath("$.roles.length()").value(2));
        assertThat(redisTemplate.hasKey("auth:login-fail:p3created")).isFalse();

        // Stale version returns 409
        mockMvc.perform(admin.applyWithCsrf(put("/api/admin/users/{id}", createdId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Conflict",
                                  "email": "p3created@example.com",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_USER"],
                                  "version": %d
                                }
                                """.formatted(initialVersion)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));
    }

    @Test
    void bulkDeleteHandlesRegularAndSelfDeletionSafely() throws Exception {
        User target1 = createUser("p3del01", "Pass1234!", Role.USER);
        User target2 = createUser("p3del02", "Pass1234!", Role.USER);
        User selfAdmin = createUser("p3selfadm", "Pass1234!", Role.ADMIN);

        SessionClient admin = login("p3selfadm", "Pass1234!");

        mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users/bulk-delete"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[" + target1.getId() + "," + target2.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedCount").value(2))
                .andExpect(jsonPath("$.selfDeleted").value(false));

        assertThat(userRepository.findByIdAndDeletedAtIsNull(target1.getId())).isEmpty();
        assertThat(userRepository.findById(target1.getId())).get()
                .satisfies(u -> {
                    assertThat(u.isDeleted()).isTrue();
                    assertThat(u.isEnabled()).isFalse();
                });
        assertThat(userRepository.findByIdAndDeletedAtIsNull(target2.getId())).isEmpty();
        assertThat(userRepository.findById(target2.getId())).get()
                .satisfies(u -> {
                    assertThat(u.isDeleted()).isTrue();
                    assertThat(u.isEnabled()).isFalse();
                });

        // Self delete invalidates session and removes from active users (MIG-13)
        mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users/bulk-delete"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[" + selfAdmin.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedCount").value(1))
                .andExpect(jsonPath("$.selfDeleted").value(true));

        assertThat(userRepository.findByIdAndDeletedAtIsNull(selfAdmin.getId())).isEmpty();
        assertThat(userRepository.findById(selfAdmin.getId())).get()
                .satisfies(u -> {
                    assertThat(u.isDeleted()).isTrue();
                    assertThat(u.isEnabled()).isFalse();
                });
        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .doesNotContain("p3selfadm");

        mockMvc.perform(admin.apply(get("/api/auth/me")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void activeUsersRolesAndMasterReloadWorkCorrectly() throws Exception {
        SessionClient admin = login("administrator", "administrator");
        login("administrator", "administrator"); // second session for same user must deduplicate
        login("normaluser", "normaluser");

        mockMvc.perform(admin.apply(get("/api/admin/active-users")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));

        mockMvc.perform(admin.apply(get("/api/admin/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.enabledUsers").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.activeUsers").value(2));

        mockMvc.perform(admin.apply(get("/api/admin/roles")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value(Role.ADMIN))
                .andExpect(jsonPath("$[1].value").value(Role.USER));

        // GET /api/admin/reload is rejected (POST only)
        mockMvc.perform(admin.apply(get("/api/admin/reload")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));

        roleRepository.saveAndFlush(new Role("ROLE_AUDITOR", "Auditor role"));

        mockMvc.perform(admin.applyWithCsrf(post("/api/admin/reload")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(admin.apply(get("/api/admin/roles")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].value").value("ROLE_AUDITOR"));
    }

    private User createUser(String username, String rawPassword, String roleName) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            Role role = roleRepository.findById(roleName).orElseThrow();
            User user = new User(username, passwordEncoder.encode(rawPassword), "Test", "User", username + "@example.com");
            user.setEnabled(true);
            user.setAccountLocked(false);
            user.addRole(role);
            return userRepository.saveAndFlush(user);
        });
    }

    private SessionClient login(String username, String password) throws Exception {
        SessionClient client = new SessionClient();
        MockHttpServletResponse csrfResponse = mockMvc.perform(client.apply(get("/api/auth/csrf")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(csrfResponse);
        Cookie xsrf = client.cookies.get("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        client.csrf = xsrf.getValue();

        MockHttpServletResponse loginResponse = mockMvc.perform(client.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(loginResponse);
        return client;
    }

    private static final class SessionClient {
        private final Map<String, Cookie> cookies = new LinkedHashMap<>();
        private String csrf;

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

        MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder builder) {
            if (!cookies.isEmpty()) {
                builder.cookie(cookies.values().toArray(Cookie[]::new));
            }
            return builder;
        }

        MockHttpServletRequestBuilder applyWithCsrf(MockHttpServletRequestBuilder builder) {
            return apply(builder).header("X-XSRF-TOKEN", csrf);
        }
    }
}
