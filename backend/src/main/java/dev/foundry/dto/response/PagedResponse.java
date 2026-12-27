package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Paginated response wrapper (1-indexed page)")
public record PagedResponse<T>(
        @Schema(description = "Page items", requiredMode = Schema.RequiredMode.REQUIRED)
        List<T> items,
        @Schema(description = "Current page number (1-indexed)", requiredMode = Schema.RequiredMode.REQUIRED)
        int page,
        @Schema(description = "Page size", requiredMode = Schema.RequiredMode.REQUIRED)
        int size,
        @Schema(description = "Total number of matching elements", requiredMode = Schema.RequiredMode.REQUIRED)
        long totalElements,
        @Schema(description = "Total number of pages", requiredMode = Schema.RequiredMode.REQUIRED)
        int totalPages
) {
}
