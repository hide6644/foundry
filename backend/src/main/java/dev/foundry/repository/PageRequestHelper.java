package dev.foundry.repository;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PageRequestHelper {

    public static final int DEFAULT_MAX_PAGE_SIZE = 100;

    private PageRequestHelper() {
    }

    public static Pageable toPageable(
            int page,
            int size,
            String sortParam,
            Set<String> allowedSortFields,
            String defaultSortField
    ) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), DEFAULT_MAX_PAGE_SIZE);
        Sort sort = parseSort(sortParam, allowedSortFields, defaultSortField);
        return PageRequest.of(safePage - 1, safeSize, sort);
    }

    public static Sort parseSort(
            String sortParam,
            Set<String> allowedSortFields,
            String defaultSortField
    ) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.ASC, defaultSortField);
        }
        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        if (allowedSortFields == null || !allowedSortFields.contains(property)) {
            property = defaultSortField;
        }
        Sort.Direction direction = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }
}
