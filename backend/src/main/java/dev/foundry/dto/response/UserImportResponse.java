package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Result of bulk user import with partial-success details")
public record UserImportResponse(
        @Schema(description = "Number of successfully imported users", requiredMode = Schema.RequiredMode.REQUIRED)
        int successCount,
        @Schema(description = "Row-level validation errors", requiredMode = Schema.RequiredMode.REQUIRED)
        List<ImportErrorDetail> errors
) {
}
