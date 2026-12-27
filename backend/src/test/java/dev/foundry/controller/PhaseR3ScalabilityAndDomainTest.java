package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.opencsv.CSVReader;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.RoleRepository;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.service.AdminSystemService;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class PhaseR3ScalabilityAndDomainTest {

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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ActiveUserTracker activeUserTracker;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        redisTemplate.delete(AdminSystemService.ROLES_CACHE_KEY);
        redisTemplate.delete(ActiveUserTracker.ACTIVE_USERS_KEY);
        jdbcTemplate.update("DELETE FROM persistent_logins");
    }

    @Test
    void rolesAreCachedInRedisWithTtlAndReloadRefreshesCache() throws Exception {
        SessionClient admin = login("administrator", "administrator", false);
        try {
            assertThat(redisTemplate.hasKey(AdminSystemService.ROLES_CACHE_KEY)).isFalse();

            mockMvc.perform(admin.apply(get("/api/admin/roles")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].value").value(Role.ADMIN))
                    .andExpect(jsonPath("$[1].value").value(Role.USER));

            Long ttl = redisTemplate.getExpire(AdminSystemService.ROLES_CACHE_KEY, TimeUnit.SECONDS);
            assertThat(ttl).isNotNull().isGreaterThan(0L).isLessThanOrEqualTo(300L);

            roleRepository.saveAndFlush(new Role("ROLE_R3_TEST", "R3 test role"));
            mockMvc.perform(admin.applyWithCsrf(post("/api/admin/reload")))
                    .andExpect(status().isOk());

            mockMvc.perform(admin.apply(get("/api/admin/roles")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].value", org.hamcrest.Matchers.hasItem("ROLE_R3_TEST")));

            // Cache expiry/eviction reloads directly from DB without manual /reload
            redisTemplate.delete(AdminSystemService.ROLES_CACHE_KEY);
            roleRepository.saveAndFlush(new Role("ROLE_R3_TTL", "R3 TTL role"));

            mockMvc.perform(admin.apply(get("/api/admin/roles")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].value", org.hamcrest.Matchers.hasItem("ROLE_R3_TTL")));
        } finally {
            roleRepository.deleteById("ROLE_R3_TEST");
            roleRepository.deleteById("ROLE_R3_TTL");
            roleRepository.flush();
            redisTemplate.delete(AdminSystemService.ROLES_CACHE_KEY);
        }
    }

    @Test
    void softDeleteDisablesLoginHidesFromSearchRevokesTokensAndAllowsReregistration() throws Exception {
        User softUser = createUser("r3softusr", "StrongPass123!", "r3softusr@example.com");
        login("r3softusr", "StrongPass123!", true);

        Integer tokensBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM persistent_logins WHERE username = ?",
                Integer.class,
                "r3softusr"
        );
        assertThat(tokensBefore).isEqualTo(1);
        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .contains("r3softusr");

        SessionClient admin = login("administrator", "administrator", false);
        mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users/bulk-delete"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[" + softUser.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedCount").value(1))
                .andExpect(jsonPath("$.selfDeleted").value(false));

        User deletedRow = userRepository.findById(softUser.getId()).orElseThrow();
        assertThat(deletedRow.getDeletedAt()).isNotNull();
        assertThat(deletedRow.isEnabled()).isFalse();

        Integer tokensAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM persistent_logins WHERE username = ?",
                Integer.class,
                "r3softusr"
        );
        assertThat(tokensAfter).isZero();
        assertThat(activeUserTracker.getActiveUsers())
                .extracting(ActiveUserTracker.ActiveUserEntry::username)
                .doesNotContain("r3softusr");

        mockMvc.perform(admin.apply(get("/api/admin/users/{id}", softUser.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(admin.apply(get("/api/admin/users")).param("username", "r3softusr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Login rejected for soft-deleted user
        SessionClient guest = new SessionClient();
        guest.csrf = fetchCsrf(guest);
        mockMvc.perform(guest.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"r3softusr\",\"password\":\"StrongPass123!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized());

        // Same username and email can be registered again (partial unique index)
        mockMvc.perform(guest.applyWithCsrf(post("/api/auth/signup"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "r3softusr",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Reborn",
                                  "email": "r3softusr@example.com"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void supportsLongRfcEmailsUpTo254CharsAndRejectsOver255() throws Exception {
        SessionClient admin = login("administrator", "administrator", false);

        String email120 = "a".repeat(40) + "@" + "b".repeat(30) + "." + "c".repeat(36) + ".example.com";
        assertThat(email120).hasSize(120);

        String createBody = mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "r3longemail",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Long",
                                  "email": "%s",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_USER"]
                                }
                                """.formatted(email120)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email120))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        JsonNode created = objectMapper.readTree(createBody);
        long userId = created.get("id").asLong();
        long version = created.get("version").asLong();

        mockMvc.perform(admin.apply(get("/api/admin/users")).param("email", "b".repeat(30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].username").value("r3longemail"));

        // 254-char RFC-valid email (local=60, @=1, labels=60+1+60+1+59+1+11=193 -> total 254)
        String email254 = "l".repeat(60) + "@" + "d".repeat(60) + "." + "e".repeat(60) + "." + "f".repeat(59) + ".example.com";
        assertThat(email254).hasSize(254);

        mockMvc.perform(admin.applyWithCsrf(put("/api/admin/users/{id}", userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Long",
                                  "email": "%s",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_USER"],
                                  "version": %d
                                }
                                """.formatted(email254, version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email254));

        // 256-char email rejected with 400
        String email256 = "x".repeat(60) + "@" + "d".repeat(60) + "." + "e".repeat(60) + "." + "f".repeat(61) + ".example.com";
        assertThat(email256).hasSize(256);

        mockMvc.perform(admin.applyWithCsrf(put("/api/admin/users/{id}", userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Long",
                                  "email": "%s",
                                  "enabled": true,
                                  "accountLocked": false,
                                  "roles": ["ROLE_USER"],
                                  "version": %d
                                }
                                """.formatted(email256, version + 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void streamingExportsRespectSearchFiltersExcludeSoftDeletedAndOmitPasswords() throws Exception {
        createUser("r3exp_keep", "StrongPass123!", "r3exp_keep@example.com");
        createUser("r3exp_other", "StrongPass123!", "r3exp_other@example.com");
        User deleted = createUser("r3exp_deleted", "StrongPass123!", "r3exp_deleted@example.com");

        SessionClient admin = login("administrator", "administrator", false);
        mockMvc.perform(admin.applyWithCsrf(post("/api/admin/users/bulk-delete"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[" + deleted.getId() + "]}"))
                .andExpect(status().isOk());

        // CSV
        MvcResult csvResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "csv")
                        .param("username", "r3exp_keep"))
                .andExpect(request().asyncStarted())
                .andReturn();
        String csvText = new String(
                mockMvc.perform(asyncDispatch(csvResult))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray(),
                StandardCharsets.UTF_8
        );
        assertThat(csvText).contains("r3exp_keep")
                .doesNotContain("r3exp_other")
                .doesNotContain("r3exp_deleted")
                .doesNotContain("{bcrypt}")
                .doesNotContain("password");
        try (CSVReader reader = new CSVReader(new StringReader(csvText))) {
            List<String[]> rows = reader.readAll();
            assertThat(rows).hasSize(2);
        }

        // XLSX
        MvcResult xlsxResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "xlsx")
                        .param("username", "r3exp_keep"))
                .andExpect(request().asyncStarted())
                .andReturn();
        byte[] xlsxBytes = mockMvc.perform(asyncDispatch(xlsxResult))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            Row dataRow = sheet.getRow(1);
            assertThat(dataRow.getCell(0).getStringCellValue()).isEqualTo("r3exp_keep");
            assertThat(dataRow.getCell(3).getStringCellValue()).isEqualTo("r3exp_keep@example.com");
        }

        // XML
        MvcResult xmlResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "xml")
                        .param("username", "r3exp_keep"))
                .andExpect(request().asyncStarted())
                .andReturn();
        String xmlText = new String(
                mockMvc.perform(asyncDispatch(xmlResult))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray(),
                StandardCharsets.UTF_8
        );
        assertThat(xmlText)
                .contains("<username>r3exp_keep</username>")
                .doesNotContain("r3exp_other")
                .doesNotContain("r3exp_deleted")
                .doesNotContain("{bcrypt}")
                .doesNotContain("<password>");
    }

    private User createUser(String username, String rawPassword, String email) {
        Role role = roleRepository.findById(Role.USER).orElseThrow();
        User user = new User(username, passwordEncoder.encode(rawPassword), "R3", "User", email);
        user.setEnabled(true);
        user.setAccountLocked(false);
        user.addRole(role);
        return userRepository.saveAndFlush(user);
    }

    private SessionClient login(String username, String password, boolean rememberMe) throws Exception {
        SessionClient client = new SessionClient();
        client.csrf = fetchCsrf(client);
        MockHttpServletResponse loginResponse = mockMvc.perform(client.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"rememberMe\":" + rememberMe + "}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(loginResponse);
        return client;
    }

    private String fetchCsrf(SessionClient client) throws Exception {
        MockHttpServletResponse csrfResponse = mockMvc.perform(client.apply(get("/api/auth/csrf")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(csrfResponse);
        Cookie xsrf = client.cookies.get("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        return xsrf.getValue();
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
