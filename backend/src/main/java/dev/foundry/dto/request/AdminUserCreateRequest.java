package dev.foundry.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import dev.foundry.validation.StrongPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

@Schema(description = "Admin user creation request payload")
public record AdminUserCreateRequest(
        @NotBlank
        @Size(min = 3, max = 32)
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "{foundry.validation.Username.message}")
        @Schema(description = "Username (3-32 characters: letters, digits, ., _, -)", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @NotBlank
        @Size(max = 80)
        @StrongPassword
        @Schema(description = "Password (up to 80 characters, meeting minimum length and strength policy)", requiredMode = Schema.RequiredMode.REQUIRED)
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
        @Size(max = 255)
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
    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "{foundry.validation.ConfirmPassword.message}")
    public boolean isConfirmPasswordValid() {
        return Objects.equals(password, confirmPassword);
    }
}
