package dev.foundry.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import dev.foundry.validation.StrongPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Objects;

@Schema(description = "Password change request payload (authenticated user)")
public record PasswordChangeRequest(
        @NotBlank
        @Size(max = 80)
        @Schema(description = "Current password", requiredMode = Schema.RequiredMode.REQUIRED)
        String currentPassword,
        @NotBlank
        @Size(max = 80)
        @StrongPassword
        @Schema(description = "New password (up to 80 characters, meeting minimum length and strength policy)", requiredMode = Schema.RequiredMode.REQUIRED)
        String newPassword,
        @NotBlank
        @Size(max = 80)
        @Schema(description = "Confirmation password matching newPassword", requiredMode = Schema.RequiredMode.REQUIRED)
        String confirmPassword
) {
    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "{foundry.validation.ConfirmPassword.message}")
    public boolean isConfirmPasswordValid() {
        return Objects.equals(newPassword, confirmPassword);
    }
}
