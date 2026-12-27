package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Active online user entry")
public record ActiveUserResponse(
        @Schema(description = "Username", requiredMode = Schema.RequiredMode.REQUIRED)
        String username,
        @Schema(description = "Email address", requiredMode = Schema.RequiredMode.REQUIRED)
        String email
) {
}
