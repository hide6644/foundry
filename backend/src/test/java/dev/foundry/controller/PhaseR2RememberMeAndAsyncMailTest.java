package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import dev.foundry.domain.User;
import dev.foundry.mail.MailService;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.servlet.http.Cookie;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class PhaseR2RememberMeAndAsyncMailTest {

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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MailService mailService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        jdbcTemplate.update("DELETE FROM persistent_logins");
        redisTemplate.delete(ActiveUserTracker.ACTIVE_USERS_KEY);
    }

    @Test
    void rememberMePersistsRotatesTokenAndLogoutRevokesOnlyCurrentSeries() throws Exception {
        // Login session A with rememberMe=true
        CookieJar jarA = new CookieJar();
        String csrfA = fetchCsrf(jarA);
        MockHttpServletResponse loginA = mockMvc.perform(applyCsrf(jarA, csrfA, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"administrator\",\"rememberMe\":true}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        jarA.update(loginA);

        Cookie cookieA1 = jarA.get("REMEMBER_ME");
        assertThat(cookieA1).isNotNull();
        String seriesA = extractSeries(cookieA1.getValue());
        assertThat(countTokensForUser("administrator")).isEqualTo(1);
        String tokenA1 = findTokenBySeries(seriesA);

        // Login session B with rememberMe=true
        CookieJar jarB = new CookieJar();
        String csrfB = fetchCsrf(jarB);
        MockHttpServletResponse loginB = mockMvc.perform(applyCsrf(jarB, csrfB, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"administrator\",\"password\":\"administrator\",\"rememberMe\":true}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        jarB.update(loginB);

        Cookie cookieB1 = jarB.get("REMEMBER_ME");
        assertThat(cookieB1).isNotNull();
        String seriesB = extractSeries(cookieB1.getValue());
        assertThat(seriesB).isNotEqualTo(seriesA);
        assertThat(countTokensForUser("administrator")).isEqualTo(2);
        String tokenB1 = findTokenBySeries(seriesB);

        // Authenticate using ONLY cookieA1 (no SESSION cookie) -> triggers token rotation
        MockHttpServletResponse rememberMeResponse = mockMvc.perform(get("/api/auth/me").cookie(cookieA1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"))
                .andReturn()
                .getResponse();

        Cookie cookieA2 = rememberMeResponse.getCookie("REMEMBER_ME");
        assertThat(cookieA2).isNotNull();
        assertThat(cookieA2.getValue()).isNotEqualTo(cookieA1.getValue());
        assertThat(extractSeries(cookieA2.getValue())).isEqualTo(seriesA);

        String tokenA2 = findTokenBySeries(seriesA);
        assertThat(tokenA2).isNotEqualTo(tokenA1);
        assertThat(findTokenBySeries(seriesB)).isEqualTo(tokenB1);

        // Logout session A with rotated cookieA2 -> deletes ONLY seriesA
        jarA.update(rememberMeResponse);
        String logoutCsrf = fetchCsrf(jarA);
        mockMvc.perform(applyCsrf(jarA, logoutCsrf, post("/api/auth/logout")))
                .andExpect(status().isNoContent());

        assertThat(countTokensBySeries(seriesA)).isZero();
        assertThat(countTokensBySeries(seriesB)).isEqualTo(1);

        // Session B's remember-me cookie still authenticates
        mockMvc.perform(get("/api/auth/me").cookie(cookieB1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("administrator"));
    }

    @Test
    void mailIsNotSentWhenDatabaseTransactionRollsBack() {
        User admin = userRepository.findByUsername("administrator").orElseThrow();

        transactionTemplate.executeWithoutResult(status -> {
            mailService.sendPasswordUpdatedMail(admin, Locale.ENGLISH);
            status.setRollbackOnly();
        });

        assertThat(greenMail.waitForIncomingEmail(300, 1)).isFalse();
        assertThat(greenMail.getReceivedMessages()).isEmpty();
    }

    private int countTokensForUser(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM persistent_logins WHERE username = ?",
                Integer.class,
                username
        );
        return count == null ? 0 : count;
    }

    private int countTokensBySeries(String series) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM persistent_logins WHERE series = ?",
                Integer.class,
                series
        );
        return count == null ? 0 : count;
    }

    private String findTokenBySeries(String series) {
        List<String> tokens = jdbcTemplate.queryForList(
                "SELECT token FROM persistent_logins WHERE series = ?",
                String.class,
                series
        );
        assertThat(tokens).hasSize(1);
        return tokens.getFirst();
    }

    private String extractSeries(String rawCookieValue) {
        String padded = rawCookieValue;
        int rem = padded.length() % 4;
        if (rem > 0) {
            padded = padded + "=".repeat(4 - rem);
        }
        String decoded = new String(Base64.getDecoder().decode(padded), StandardCharsets.UTF_8);
        String[] parts = decoded.split(":", 2);
        assertThat(parts).hasSize(2);
        return URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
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
