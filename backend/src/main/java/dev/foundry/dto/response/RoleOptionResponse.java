package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Role select option")
public record RoleOptionResponse(
        @Schema(description = "Role name value", example = "ROLE_USER", requiredMode = Schema.RequiredMode.REQUIRED)
        String value,
        @Schema(description = "Role display label", example = "Default role for all Users", requiredMode = Schema.RequiredMode.REQUIRED)
        String label
) {
}
