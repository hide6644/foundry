package dev.foundry.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.foundry.repository.UserRepository;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.servlet.http.Cookie;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class PhaseR2AsyncMailResilienceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @MockitoSpyBean
    private MailTransport mailTransport;

    @BeforeEach
    void setUp() {
        reset(mailTransport);
    }

    @Test
    void smtpDelayAndFailureDoNotBlockSignupResponseAndRetriesUpToLimit() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        CountDownLatch latch = new CountDownLatch(3);

        doAnswer(invocation -> {
            int attempt = attempts.incrementAndGet();
            latch.countDown();
            if (attempt == 1) {
                Thread.sleep(200);
            }
            throw new MailSendException("Simulated SMTP outage #" + attempt);
        }).when(mailTransport).send(any(MailMessage.class));

        MockHttpServletResponse csrfResponse = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        Cookie xsrf = csrfResponse.getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();

        mockMvc.perform(post("/api/auth/signup")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "r2failusr",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Fail",
                                  "email": "r2failusr@example.com"
                                }
                                """))
                .andExpect(status().isCreated());

        assertThat(userRepository.findByUsername("r2failusr")).isPresent();
        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void transientSmtpFailureRecoversOnRetry() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        CountDownLatch latch = new CountDownLatch(2);

        doAnswer(invocation -> {
            int attempt = attempts.incrementAndGet();
            latch.countDown();
            if (attempt == 1) {
                throw new MailSendException("Temporary SMTP error");
            }
            return null;
        }).when(mailTransport).send(any(MailMessage.class));

        MockHttpServletResponse csrfResponse = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        Cookie xsrf = csrfResponse.getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();

        mockMvc.perform(post("/api/auth/signup")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "r2retryusr",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "Retry",
                                  "email": "r2retryusr@example.com"
                                }
                                """))
                .andExpect(status().isCreated());

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(attempts.get()).isEqualTo(2);
    }
}
