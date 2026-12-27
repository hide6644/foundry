package dev.foundry.repository;

import dev.foundry.domain.User;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class UserSpecifications {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private UserSpecifications() {
    }

    public static Specification<User> withFilters(String username, String email) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (hasText(username)) {
                String pattern = "%" + escapeLike(username.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.like(cb.lower(root.get("username")), pattern, LIKE_ESCAPE_CHAR));
            }
            if (hasText(email)) {
                String pattern = "%" + escapeLike(email.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.like(cb.lower(root.get("email")), pattern, LIKE_ESCAPE_CHAR));
            }

            return predicates.isEmpty()
                    ? cb.conjunction()
                    : cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
