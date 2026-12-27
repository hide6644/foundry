package dev.foundry.dto.response;

import dev.foundry.domain.Role;
import dev.foundry.domain.User;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

@Schema(description = "Authenticated user profile response")
public record AuthUserResponse(
        @Schema(description = "User ID", requiredMode = Schema.RequiredMode.REQUIRED)
        Long id,
        @Schema(description = "Username", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @Schema(description = "First name", requiredMode = Schema.RequiredMode.REQUIRED)
        String firstName,
        @Schema(description = "Last name")
        String lastName,
        @Schema(description = "Email address", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,
        @Schema(description = "Whether the account is enabled", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean enabled,
        @Schema(description = "Whether the account is locked", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean accountLocked,
        @Schema(description = "Temporary lockout expiration timestamp (UTC)")
        Instant lockedUntil,
        @Schema(description = "Account expiration timestamp (UTC)")
        Instant accountExpiredDate,
        @Schema(description = "Credentials/password expiration timestamp (UTC)")
        Instant credentialsExpiredDate,
        @Schema(description = "Optimistic lock version", requiredMode = Schema.RequiredMode.REQUIRED)
        Long version,
        @Schema(description = "Assigned role names", requiredMode = Schema.RequiredMode.REQUIRED)
        List<String> roles
) {
    public static AuthUserResponse from(User user) {
        List<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .toList();
        return new AuthUserResponse(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.isEnabled(),
                user.isAccountLocked(),
                user.getLockedUntil(),
                user.getAccountExpiredDate(),
                user.getCredentialsExpiredDate(),
                user.getVersion(),
                roleNames
        );
    }
}
