package dev.foundry.dto.request;

import dev.foundry.validation.CompareStrings;
import dev.foundry.validation.StringComparisonMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@CompareStrings(
        propertyNames = {"confirmPassword", "newPassword"},
        comparisonMode = StringComparisonMode.EQUAL,
        message = "{common.validator.constraints.ConfirmPassword.message}"
)
@Schema(description = "Password reset request payload (token-based, unauthenticated)")
public record PasswordResetRequest(
        @NotBlank
        @Schema(description = "Username", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @NotBlank
        @Schema(description = "One-time password reset token", requiredMode = Schema.RequiredMode.REQUIRED)
        String token,
        @NotBlank
        @Size(min = 6, max = 80)
        @Schema(description = "New password (6-80 characters)", requiredMode = Schema.RequiredMode.REQUIRED)
        String newPassword,
        @NotBlank
        @Size(max = 80)
        @Schema(description = "Confirmation password matching newPassword", requiredMode = Schema.RequiredMode.REQUIRED)
        String confirmPassword
) {
}
