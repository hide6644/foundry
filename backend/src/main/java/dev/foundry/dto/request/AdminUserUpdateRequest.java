package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;

@Schema(description = "Admin user update request payload (excludes password)")
public record AdminUserUpdateRequest(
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
        @Schema(description = "Whether the account is enabled", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean enabled,
        @Schema(description = "Whether the account is locked", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean accountLocked,
        @Schema(description = "Account expiration timestamp (UTC)")
        Instant accountExpiredDate,
        @Schema(description = "Credentials/password expiration timestamp (UTC)")
        Instant credentialsExpiredDate,
        @NotEmpty
        @Schema(description = "Assigned role names", requiredMode = Schema.RequiredMode.REQUIRED)
        Set<@NotBlank String> roles,
        @NotNull
        @Schema(description = "Optimistic lock version", requiredMode = Schema.RequiredMode.REQUIRED)
        Long version
) {
}
