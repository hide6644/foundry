package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Service health check response")
public record HealthResponse(
        @Schema(description = "Current service status", example = "UP", requiredMode = Schema.RequiredMode.REQUIRED)
        String status,
        @Schema(description = "Service name", example = "foundry", requiredMode = Schema.RequiredMode.REQUIRED)
        String service,
        @Schema(description = "UTC timestamp when the health check was executed", requiredMode = Schema.RequiredMode.REQUIRED)
        OffsetDateTime timestamp
) {
}
