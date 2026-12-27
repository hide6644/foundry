package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "Bulk delete users request payload")
public record BulkDeleteUsersRequest(
        @NotEmpty
        @Schema(description = "User IDs to delete", requiredMode = Schema.RequiredMode.REQUIRED)
        List<@NotNull Long> userIds
) {
}
