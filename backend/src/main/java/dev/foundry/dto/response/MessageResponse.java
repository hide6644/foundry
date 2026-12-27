package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Simple localized message response")
public record MessageResponse(
        @Schema(description = "Localized message", requiredMode = Schema.RequiredMode.REQUIRED)
        String message
) {
}
