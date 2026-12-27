package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Standard API error response")
public record ErrorResponse(
        @Schema(description = "Machine-readable error code", requiredMode = Schema.RequiredMode.REQUIRED)
        String code,
        @Schema(description = "Localized human-readable error message", requiredMode = Schema.RequiredMode.REQUIRED)
        String message,
        @Schema(description = "Field-level validation errors", requiredMode = Schema.RequiredMode.REQUIRED)
        List<FieldErrorDetail> fieldErrors
) {
    public ErrorResponse(String code, String message) {
        this(code, message, List.of());
    }
}
