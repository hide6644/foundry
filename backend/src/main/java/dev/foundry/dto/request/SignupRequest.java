package dev.foundry.dto.request;

import dev.foundry.validation.BasicLatin;
import dev.foundry.validation.CompareStrings;
import dev.foundry.validation.StringComparisonMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@CompareStrings(
        propertyNames = {"confirmPassword", "password"},
        comparisonMode = StringComparisonMode.EQUAL,
        message = "{common.validator.constraints.ConfirmPassword.message}"
)
@Schema(description = "Self-service signup request payload")
public record SignupRequest(
        @NotBlank
        @BasicLatin
        @Size(min = 6, max = 16)
        @Schema(description = "Username (6-16 basic latin characters)", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @NotBlank
        @Size(min = 6, max = 80)
        @Schema(description = "Password (6-80 characters)", requiredMode = Schema.RequiredMode.REQUIRED)
        String password,
        @NotBlank
        @Size(max = 80)
        @Schema(description = "Confirmation password matching password", requiredMode = Schema.RequiredMode.REQUIRED)
        String confirmPassword,
        @NotBlank
        @Size(max = 64)
        @Schema(description = "First name", requiredMode = Schema.RequiredMode.REQUIRED)
        String firstName,
        @Size(max = 64)
        @Schema(description = "Last name (optional)")
        String lastName,
        @NotBlank
        @Email
        @Size(max = 64)
        @Schema(description = "Email address", requiredMode = Schema.RequiredMode.REQUIRED)
        String email
) {
}
