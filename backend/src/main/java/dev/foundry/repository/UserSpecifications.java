package dev.foundry.repository;

import dev.foundry.domain.User;
import org.springframework.data.jpa.domain.Specification;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> withFilters(String username, String email) {
        return SpecificationUtils.<User>notDeleted()
                .and(SpecificationUtils.likeIgnoreCaseContains("username", username))
                .and(SpecificationUtils.likeIgnoreCaseContains("email", email));
    }
}
