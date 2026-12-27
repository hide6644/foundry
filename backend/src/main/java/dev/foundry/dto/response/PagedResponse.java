package dev.foundry.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.data.domain.Page;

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
    public static <E, D> PagedResponse<D> from(Page<E> result, Function<E, D> mapper) {
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");
        List<D> items = result.getContent().stream().map(mapper).toList();
        return new PagedResponse<>(
                items,
                result.getNumber() + 1,
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }
}
