package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One-time token validation response")
public record TokenValidationResponse(
        @Schema(description = "Whether the token is valid", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean valid
) {
}
