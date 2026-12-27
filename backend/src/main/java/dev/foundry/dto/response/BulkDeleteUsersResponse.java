package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Bulk delete users response")
public record BulkDeleteUsersResponse(
        @Schema(description = "Number of deleted user records", requiredMode = Schema.RequiredMode.REQUIRED)
        int deletedCount,
        @Schema(description = "Whether the currently authenticated user was deleted and session invalidated", requiredMode = Schema.RequiredMode.REQUIRED)
        boolean selfDeleted
) {
}
