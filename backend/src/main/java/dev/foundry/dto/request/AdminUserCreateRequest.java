package dev.foundry.dto.request;

import dev.foundry.validation.BasicLatin;
import dev.foundry.validation.CompareStrings;
import dev.foundry.validation.StringComparisonMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;

@CompareStrings(
        propertyNames = {"confirmPassword", "password"},
        comparisonMode = StringComparisonMode.EQUAL,
        message = "{common.validator.constraints.ConfirmPassword.message}"
)
@Schema(description = "Admin user creation request payload")
public record AdminUserCreateRequest(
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
        String email,
        @Schema(description = "Whether the account is enabled", defaultValue = "true")
        boolean enabled,
        @Schema(description = "Whether the account is locked", defaultValue = "false")
        boolean accountLocked,
        @Schema(description = "Account expiration timestamp (UTC)")
        Instant accountExpiredDate,
        @Schema(description = "Credentials/password expiration timestamp (UTC)")
        Instant credentialsExpiredDate,
        @NotEmpty
        @Schema(description = "Assigned role names", requiredMode = Schema.RequiredMode.REQUIRED)
        Set<@NotBlank String> roles
) {
}
