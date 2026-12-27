package dev.foundry.repository;

import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class SpecificationUtils {

    public static final char LIKE_ESCAPE_CHAR = '\\';

    private SpecificationUtils() {
    }

    public static <T> Specification<T> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    public static <T> Specification<T> likeIgnoreCaseContains(String attributeName, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return (root, query, cb) -> cb.conjunction();
        }
        String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get(attributeName)), pattern, LIKE_ESCAPE_CHAR);
    }

    public static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
