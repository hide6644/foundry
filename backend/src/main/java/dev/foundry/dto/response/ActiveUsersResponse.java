package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Active online users summary response")
public record ActiveUsersResponse(
        @Schema(description = "Unique active user count", requiredMode = Schema.RequiredMode.REQUIRED)
        int count,
        @Schema(description = "Unique active users list", requiredMode = Schema.RequiredMode.REQUIRED)
        List<ActiveUserResponse> users
) {
}
