package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "CSRF token metadata for SPA clients")
public record CsrfTokenResponse(
        @Schema(description = "CSRF token value", requiredMode = Schema.RequiredMode.REQUIRED)
        String token,
        @Schema(description = "HTTP header name to send the token in", requiredMode = Schema.RequiredMode.REQUIRED)
        String headerName,
        @Schema(description = "Request parameter name", requiredMode = Schema.RequiredMode.REQUIRED)
        String parameterName
) {
}
