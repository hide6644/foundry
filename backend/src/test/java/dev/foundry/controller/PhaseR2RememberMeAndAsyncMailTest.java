package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import dev.foundry.domain.User;
import dev.foundry.mail.MailService;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.support.GreenMailTestSupport;
import dev.foundry.support.MockMvcSessionClient;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.servlet.http.Cookie;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@Import({PostgresTestContainerConfig.class, GreenMailTestSupport.class})
@ActiveProfiles("test")
class PhaseR2RememberMeAndAsyncMailTest {

    private static final GreenMail greenMail = GreenMailTestSupport.greenMail();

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
        MockMvcSessionClient jarA = MockMvcSessionClient.login(mockMvc, "administrator", "administrator", true);

        Cookie cookieA1 = jarA.getCookie("REMEMBER_ME");
        assertThat(cookieA1).isNotNull();
        String seriesA = extractSeries(cookieA1.getValue());
        assertThat(countTokensForUser("administrator")).isEqualTo(1);
        String tokenA1 = findTokenBySeries(seriesA);

        // Login session B with rememberMe=true
        MockMvcSessionClient jarB = MockMvcSessionClient.login(mockMvc, "administrator", "administrator", true);

        Cookie cookieB1 = jarB.getCookie("REMEMBER_ME");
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
        jarA.fetchCsrf(mockMvc);
        mockMvc.perform(jarA.applyWithCsrf(post("/api/auth/logout")))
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
}
