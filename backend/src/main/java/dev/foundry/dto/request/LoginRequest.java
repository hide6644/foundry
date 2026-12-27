package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Login request payload")
public record LoginRequest(
        @NotBlank
        @Schema(description = "Username", example = "administrator", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @NotBlank
        @Schema(description = "Password", requiredMode = Schema.RequiredMode.REQUIRED)
        String password,
        @Schema(description = "Keep user signed in with Remember-Me cookie", defaultValue = "false")
        boolean rememberMe
) {
}
