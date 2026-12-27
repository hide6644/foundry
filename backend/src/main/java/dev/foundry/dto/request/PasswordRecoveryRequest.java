package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Password recovery request payload")
public record PasswordRecoveryRequest(
        @NotBlank
        @Schema(description = "Username to send password recovery email", requiredMode = Schema.RequiredMode.REQUIRED)
        String username
) {
}
