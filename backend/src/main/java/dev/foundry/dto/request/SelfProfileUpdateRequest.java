package dev.foundry.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Self-service profile update payload (never accepts roles or status flags)")
public record SelfProfileUpdateRequest(
        @NotBlank
        @Size(max = 64)
        @Schema(description = "First name", requiredMode = Schema.RequiredMode.REQUIRED)
        String firstName,
        @Size(max = 64)
        @Schema(description = "Last name (optional)")
        String lastName,
        @NotBlank
        @Email
        @Size(max = 255)
        @Schema(description = "Email address", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,
        @NotNull
        @Schema(description = "Optimistic lock version", requiredMode = Schema.RequiredMode.REQUIRED)
        Long version
) {
}
