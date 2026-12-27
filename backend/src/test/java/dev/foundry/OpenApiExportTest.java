package dev.foundry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.foundry.support.PostgresTestContainerConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfig.class)
@ActiveProfiles("test")
class OpenApiExportTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exportsOpenApiSpecContainingHealthAndAuthEndpoints() throws Exception {
        String openApiJson = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(openApiJson)
                .contains("/api/health")
                .contains("HealthResponse")
                .contains("ErrorResponse")
                .contains("FieldErrorDetail")
                .contains("/api/auth/csrf")
                .contains("/api/auth/login")
                .contains("/api/auth/logout")
                .contains("/api/auth/me")
                .contains("/api/auth/signup")
                .contains("/api/auth/signup/verify")
                .contains("/api/auth/password-recovery")
                .contains("/api/auth/password-reset/validate")
                .contains("/api/auth/password-reset")
                .contains("/api/me/password")
                .contains("\"/api/me\"")
                .contains("/api/admin/users")
                .contains("/api/admin/users/{id}")
                .contains("/api/admin/summary")
                .contains("/api/admin/active-users")
                .contains("/api/admin/roles")
                .contains("/api/admin/users/bulk-delete")
                .contains("/api/admin/users/import")
                .contains("/api/admin/users/export")
                .doesNotContain("/api/admin/reload");

        Path outputPath = Path.of("target", "openapi.json");
        Files.createDirectories(outputPath.getParent());
        Files.writeString(outputPath, openApiJson, StandardCharsets.UTF_8);
    }
}
