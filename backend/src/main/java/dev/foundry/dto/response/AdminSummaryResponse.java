package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Admin dashboard summary metrics")
public record AdminSummaryResponse(
        @Schema(description = "Total active (non-deleted) user count", requiredMode = Schema.RequiredMode.REQUIRED)
        long totalUsers,
        @Schema(description = "Enabled user count", requiredMode = Schema.RequiredMode.REQUIRED)
        long enabledUsers,
        @Schema(description = "Disabled user count", requiredMode = Schema.RequiredMode.REQUIRED)
        long disabledUsers,
        @Schema(description = "Locked user count (permanent or timed)", requiredMode = Schema.RequiredMode.REQUIRED)
        long lockedUsers,
        @Schema(description = "Currently active online user count", requiredMode = Schema.RequiredMode.REQUIRED)
        int activeUsers
) {
}
