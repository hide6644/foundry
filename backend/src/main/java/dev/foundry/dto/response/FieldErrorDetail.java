package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Field-level validation error detail")
public record FieldErrorDetail(
        @Schema(description = "Field name", requiredMode = Schema.RequiredMode.REQUIRED)
        String field,
        @Schema(description = "Error code", requiredMode = Schema.RequiredMode.REQUIRED)
        String code,
        @Schema(description = "Localized error message", requiredMode = Schema.RequiredMode.REQUIRED)
        String message
) {
}
