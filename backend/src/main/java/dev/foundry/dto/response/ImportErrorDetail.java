package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Row-level validation error from bulk user import")
public record ImportErrorDetail(
        @Schema(description = "1-indexed row number (header is 1, data starts at 2)", requiredMode = Schema.RequiredMode.REQUIRED)
        int rowNo,
        @Schema(description = "Localized field label", requiredMode = Schema.RequiredMode.REQUIRED)
        String fieldName,
        @Schema(description = "Localized validation error message", requiredMode = Schema.RequiredMode.REQUIRED)
        String message
) {
}
