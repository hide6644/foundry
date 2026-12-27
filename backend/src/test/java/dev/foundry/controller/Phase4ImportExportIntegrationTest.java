package dev.foundry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.opencsv.CSVReader;
import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import dev.foundry.repository.UserRepository;
import dev.foundry.security.ActiveUserTracker;
import dev.foundry.support.PostgresTestContainerConfig;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class Phase4ImportExportIntegrationTest {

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
    private StringRedisTemplate redisTemplate;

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
    void regularUserCannotImportOrExport() throws Exception {
        SessionClient user = login("normaluser", "normaluser");
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "users.csv", "text/csv",
                "username,firstName,lastName,email\n".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(user.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(csvFile)
                        .param("fileType", "CSV")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(user.apply(get("/api/admin/users/export")).param("format", "csv"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void rejectsInvalidFilesFormatOversizeAndXxeXml() throws Exception {
        SessionClient admin = login("administrator", "administrator");

        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(emptyFile)
                        .param("fileType", "CSV")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        MockMultipartFile bigFile = new MockMultipartFile(
                "file", "big.csv", "text/csv", new byte[2 * 1024 * 1024 + 1]
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(bigFile)
                        .param("fileType", "CSV")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        MockMultipartFile invalidFormatCsv = new MockMultipartFile(
                "file", "bad.csv", "text/csv", "a,b\n".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(invalidFormatCsv)
                        .param("fileType", "INVALID")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(admin.apply(get("/api/admin/users/export")).param("format", "pdf"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_PROCESSING_ERROR"));

        String xxeXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE users [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <users>
                  <user>
                    <username>xxeuser1</username>
                    <firstName>&xxe;</firstName>
                    <email>xxe1@example.com</email>
                  </user>
                </users>
                """;
        MockMultipartFile xxeFile = new MockMultipartFile(
                "file", "xxe.xml", "application/xml", xxeXml.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(xxeFile)
                        .param("fileType", "XML")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_PROCESSING_ERROR"));
    }

    @Test
    void csvExcelAndXmlImportsSupportPartialSuccessAndLocalizedErrors() throws Exception {
        SessionClient admin = login("administrator", "administrator");

        // 1. CSV import: row 2 valid, row 3 invalid (short username + bad email), row 4 duplicate username in batch
        String csv = """
                "ユーザ名","名前","名字","ｅメール"
                "p4csvok1","Taro","Yamada","p4csvok1@example.com"
                "ab","Bad","Row","not-an-email"
                "p4csvok1","Dup","Row","p4csvdup@example.com"
                """;
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "users.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(csvFile)
                        .param("fileType", "CSV"))
                        .header("Accept-Language", "ja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors[0].rowNo").value(3))
                .andExpect(jsonPath("$.errors[0].fieldName").value("ｅメール"))
                .andExpect(jsonPath("$.errors[1].rowNo").value(3))
                .andExpect(jsonPath("$.errors[1].fieldName").value("ユーザ名"))
                .andExpect(jsonPath("$.errors[2].rowNo").value(4))
                .andExpect(jsonPath("$.errors[2].fieldName").value("ユーザ名"));

        User importedCsv = userRepository.findByUsername("p4csvok1").orElseThrow();
        assertThat(importedCsv.isEnabled()).isFalse();
        assertThat(importedCsv.getCredentialsExpiredDate()).isNull();
        assertThat(importedCsv.getRoles()).extracting(Role::getName).containsExactly(Role.USER);

        // 2. Excel (.xlsx) import: row 2 valid, row 3 invalid email
        byte[] excelBytes = buildImportWorkbook();
        MockMultipartFile xlsxFile = new MockMultipartFile(
                "file", "users.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excelBytes
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(xlsxFile)
                        .param("fileType", "EXCEL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].rowNo").value(3))
                .andExpect(jsonPath("$.errors[0].fieldName").value("E-Mail"));

        assertThat(userRepository.findByUsername("p4xlsok1")).isPresent();

        // 3. XML import: row 2 valid, row 3 duplicate email with existing administrator
        String xml = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <users>
                  <user>
                    <username>p4xmlok1</username>
                    <firstName>Hanako</firstName>
                    <lastName>Sato</lastName>
                    <email>p4xmlok1@example.com</email>
                  </user>
                  <user>
                    <username>p4xmlbad</username>
                    <firstName>Dup</firstName>
                    <lastName>Mail</lastName>
                    <email>admin@foo.bar</email>
                  </user>
                </users>
                """;
        MockMultipartFile xmlFile = new MockMultipartFile(
                "file", "users.xml", "application/xml", xml.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(xmlFile)
                        .param("fileType", "XML")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].rowNo").value(3))
                .andExpect(jsonPath("$.errors[0].fieldName").value("E-Mail"));

        assertThat(userRepository.findByUsername("p4xmlok1")).isPresent();
        assertThat(greenMail.waitForIncomingEmail(5000, 3)).isTrue();
        assertThat(greenMail.getReceivedMessages()).hasSize(3);
    }

    @Test
    void exportsExcludePasswordsAndUseCorrectedJapaneseHeaders() throws Exception {
        SessionClient admin = login("administrator", "administrator");

        // Ensure known user with distinct firstName / lastName exists
        String seedCsv = """
                "username","firstName","lastName","email"
                "p4expusr","FirstLabel","LastLabel","p4expusr@example.com"
                """;
        mockMvc.perform(admin.applyWithCsrf(multipart("/api/admin/users/import")
                        .file(new MockMultipartFile("file", "seed.csv", "text/csv", seedCsv.getBytes(StandardCharsets.UTF_8)))
                        .param("fileType", "CSV")))
                .andExpect(status().isOk());

        // Japanese CSV export (MIG-05 & MIG-08)
        MvcResult csvResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "csv")
                        .header("Accept-Language", "ja"))
                .andExpect(request().asyncStarted())
                .andReturn();
        byte[] csvBytes = mockMvc.perform(asyncDispatch(csvResult))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("users.csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.containsString("text/csv")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        String csvText = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csvText).doesNotContain("{bcrypt}").doesNotContain("password").doesNotContain("パスワード");

        try (CSVReader reader = new CSVReader(new StringReader(csvText))) {
            List<String[]> allRows = reader.readAll();
            assertThat(allRows.getFirst()).containsExactly("ユーザ名", "名前", "名字", "ｅメール");
            assertThat(allRows).anySatisfy(row ->
                    assertThat(row).containsExactly("p4expusr", "FirstLabel", "LastLabel", "p4expusr@example.com")
            );
        }

        // Japanese Excel export (MIG-05 & MIG-08)
        MvcResult xlsxResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "xlsx")
                        .header("Accept-Language", "ja"))
                .andExpect(request().asyncStarted())
                .andReturn();
        byte[] xlsxBytes = mockMvc.perform(asyncDispatch(xlsxResult))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("users.xlsx")))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_TYPE,
                        org.hamcrest.Matchers.containsString("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                ))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            assertThat(headerRow.getCell(0).getStringCellValue()).isEqualTo("ユーザ名");
            assertThat(headerRow.getCell(1).getStringCellValue()).isEqualTo("名前");
            assertThat(headerRow.getCell(2).getStringCellValue()).isEqualTo("名字");
            assertThat(headerRow.getCell(3).getStringCellValue()).isEqualTo("ｅメール");
            assertThat(headerRow.getLastCellNum()).isEqualTo((short) 4);

            boolean found = false;
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                assertThat(row.getCell(1).getStringCellValue()).doesNotContain("{bcrypt}");
                if ("p4expusr".equals(row.getCell(0).getStringCellValue())) {
                    assertThat(row.getCell(1).getStringCellValue()).isEqualTo("FirstLabel");
                    assertThat(row.getCell(2).getStringCellValue()).isEqualTo("LastLabel");
                    assertThat(row.getCell(3).getStringCellValue()).isEqualTo("p4expusr@example.com");
                    found = true;
                }
            }
            assertThat(found).isTrue();
        }

        // XML export (MIG-08)
        MvcResult xmlResult = mockMvc.perform(admin.apply(get("/api/admin/users/export"))
                        .param("format", "xml"))
                .andExpect(request().asyncStarted())
                .andReturn();
        byte[] xmlBytes = mockMvc.perform(asyncDispatch(xmlResult))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("users.xml")))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.containsString("application/xml")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        String xmlText = new String(xmlBytes, StandardCharsets.UTF_8);
        assertThat(xmlText)
                .contains("<users>")
                .contains("<username>p4expusr</username>")
                .contains("<firstName>FirstLabel</firstName>")
                .contains("<lastName>LastLabel</lastName>")
                .contains("<email>p4expusr@example.com</email>")
                .doesNotContain("<password>")
                .doesNotContain("{bcrypt}");
    }

    @Test
    void japaneseSignupEmailRendersLocalizedSubjectAndBody() throws Exception {
        SessionClient client = new SessionClient();
        MockHttpServletResponse csrfResponse = mockMvc.perform(client.apply(get("/api/auth/csrf")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(csrfResponse);
        client.csrf = client.cookies.get("XSRF-TOKEN").getValue();

        mockMvc.perform(client.applyWithCsrf(post("/api/auth/signup"))
                        .header("Accept-Language", "ja")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "p4mailja",
                                  "password": "StrongPassword123!",
                                  "confirmPassword": "StrongPassword123!",
                                  "firstName": "太郎",
                                  "email": "p4mailja@example.com"
                                }
                                """))
                .andExpect(status().isCreated());

        assertThat(greenMail.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage[] messages = greenMail.getReceivedMessages();
        assertThat(messages).hasSize(1);
        assertThat(messages[0].getSubject()).isEqualTo("[Foundry] ユーザ登録");
        assertThat(messages[0].getContent().toString())
                .contains("ユーザは仮登録の状態です")
                .contains("/signup/verify?username=p4mailja&token=");
    }

    private byte[] buildImportWorkbook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("users");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Username");
            header.createCell(1).setCellValue("First Name");
            header.createCell(2).setCellValue("Last Name");
            header.createCell(3).setCellValue("E-Mail");

            Row validRow = sheet.createRow(1);
            validRow.createCell(0).setCellValue("p4xlsok1");
            validRow.createCell(1).setCellValue("Excel");
            validRow.createCell(2).setCellValue("User");
            validRow.createCell(3).setCellValue("p4xlsok1@example.com");

            Row invalidRow = sheet.createRow(2);
            invalidRow.createCell(0).setCellValue("p4xlsbad");
            invalidRow.createCell(1).setCellValue("Bad");
            invalidRow.createCell(2).setCellValue("Mail");
            invalidRow.createCell(3).setCellValue("invalid-email");

            workbook.write(out);
            return out.toByteArray();
        }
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

        MockMultipartHttpServletRequestBuilder applyWithCsrf(MockMultipartHttpServletRequestBuilder builder) {
            if (!cookies.isEmpty()) {
                builder.cookie(cookies.values().toArray(Cookie[]::new));
            }
            return (MockMultipartHttpServletRequestBuilder) builder.header("X-XSRF-TOKEN", csrf);
        }
    }
}
