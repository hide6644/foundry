package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Signup verification request payload")
public record SignupVerifyRequest(
        @NotBlank
        @Schema(description = "Username", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @NotBlank
        @Schema(description = "One-time verification token", requiredMode = Schema.RequiredMode.REQUIRED)
        String token
) {
}
