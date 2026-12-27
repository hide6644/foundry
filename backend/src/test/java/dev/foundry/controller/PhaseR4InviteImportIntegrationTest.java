package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import dev.foundry.domain.User;
import dev.foundry.repository.UserRepository;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class PhaseR4InviteImportIntegrationTest {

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

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
    }

    @Test
    void importedUsersReceiveInviteEmailCannotLoginBeforeActivationAndCanLoginAfterPasswordSetup() throws Exception {
        SessionClient admin = login("administrator", "administrator");

        // 1. Import 4-column CSV (1 valid, 1 invalid)
        String csv = """
                "username","firstName","lastName","email"
                "r4csvinv","Csv","Invitee","r4csvinv@example.com"
                "ab","Bad","Row","not-an-email"
                """;
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "invite.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(csvFile)
                        .param("fileType", "CSV")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(2));

        // 2. Import 4-column Excel (1 valid)
        byte[] xlsxBytes = buildFourColumnWorkbook();
        MockMultipartFile xlsxFile = new MockMultipartFile(
                "file", "invite.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                xlsxBytes
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(xlsxFile)
                        .param("fileType", "EXCEL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(0));

        // 3. Import 4-column XML (1 valid)
        String xml = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <users>
                  <user>
                    <username>r4xmlinv</username>
                    <firstName>Xml</firstName>
                    <lastName>Invitee</lastName>
                    <email>r4xmlinv@example.com</email>
                  </user>
                </users>
                """;
        MockMultipartFile xmlFile = new MockMultipartFile(
                "file", "invite.xml", "application/xml", xml.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(xmlFile)
                        .param("fileType", "XML")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(0));

        // Verify 3 invitation emails arrived (none for the failed CSV row)
        assertThat(greenMail.waitForIncomingEmail(5000, 3)).isTrue();
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(3);

        // Find invitation email for r4csvinv by recipient address (async ordering is non-deterministic)
        String csvInviteBody = findBodyForRecipient(messages, "r4csvinv@example.com");
        assertThat(csvInviteBody).contains("/password-reset?username=r4csvinv&token=");
        assertThat(findBodyForRecipient(messages, "r4xlsinv@example.com"))
                .contains("/password-reset?username=r4xlsinv&token=");
        assertThat(findBodyForRecipient(messages, "r4xmlinv@example.com"))
                .contains("/password-reset?username=r4xmlinv&token=");

        // Before password setup: user is disabled and cannot log in
        User imported = userRepository.findByUsername("r4csvinv").orElseThrow();
        assertThat(imported.isEnabled()).isFalse();

        SessionClient invitee = new SessionClient();
        invitee.csrf = fetchCsrf(invitee);
        mockMvc.perform(invitee.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"r4csvinv\",\"password\":\"InvitedStrongPass1!\",\"rememberMe\":false}"))
                .andExpect(status().isUnauthorized());

        // Validate invitation token & set initial password
        String token = extractToken(csvInviteBody);
        mockMvc.perform(get("/api/auth/password-reset/validate")
                        .param("username", "r4csvinv")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mockMvc.perform(invitee.applyWithCsrf(post("/api/auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "r4csvinv",
                                  "token": "%s",
                                  "newPassword": "InvitedStrongPass1!",
                                  "confirmPassword": "InvitedStrongPass1!"
                                }
                                """.formatted(token)))
                .andExpect(status().isOk());

        // After password setup: user is enabled and can log in
        assertThat(userRepository.findByUsername("r4csvinv").orElseThrow().isEnabled()).isTrue();
        mockMvc.perform(invitee.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"r4csvinv\",\"password\":\"InvitedStrongPass1!\",\"rememberMe\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("r4csvinv"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    private String findBodyForRecipient(MimeMessage[] messages, String recipient) throws Exception {
        return Arrays.stream(messages)
                .filter(message -> {
                    try {
                        return message.getAllRecipients()[0].toString().toLowerCase().contains(recipient.toLowerCase());
                    } catch (Exception ex) {
                        return false;
                    }
                })
                .findFirst()
                .orElseThrow(() -> new AssertionError("No email found for recipient: " + recipient))
                .getContent()
                .toString();
    }

    private String extractToken(String mailBody) {
        Matcher matcher = TOKEN_PATTERN.matcher(mailBody);
        assertThat(matcher.find()).as("Expected token in mail body: %s", mailBody).isTrue();
        return URLDecoder.decode(matcher.group(1), StandardCharsets.UTF_8);
    }

    private byte[] buildFourColumnWorkbook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("users");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Username");
            header.createCell(1).setCellValue("First Name");
            header.createCell(2).setCellValue("Last Name");
            header.createCell(3).setCellValue("E-Mail");

            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("r4xlsinv");
            row.createCell(1).setCellValue("Excel");
            row.createCell(2).setCellValue("Invitee");
            row.createCell(3).setCellValue("r4xlsinv@example.com");

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private SessionClient login(String username, String password) throws Exception {
        SessionClient client = new SessionClient();
        client.csrf = fetchCsrf(client);
        MockHttpServletResponse loginResponse = mockMvc.perform(client.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"rememberMe\":false}"))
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

        MockMultipartHttpServletRequestBuilder applyWithCsrf(MockMultipartHttpServletRequestBuilder builder) {
            if (!cookies.isEmpty()) {
                builder.cookie(cookies.values().toArray(Cookie[]::new));
            }
            return (MockMultipartHttpServletRequestBuilder) builder.header("X-XSRF-TOKEN", csrf);
        }
    }
}
