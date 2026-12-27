package dev.foundry.repository;

import static org.assertj.core.api.Assertions.assertThat;

import dev.foundry.dto.response.PagedResponse;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageRequestHelperTest {

    private static final Set<String> ALLOWED = Set.of("id", "username", "email");

    @Test
    void toPageableConvertsOneIndexedPageToZeroIndexed() {
        Pageable pageable = PageRequestHelper.toPageable(2, 10, "email,desc", ALLOWED, "username");

        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "email"));
    }

    @Test
    void toPageableClampsNonPositivePageAndSize() {
        Pageable pageable = PageRequestHelper.toPageable(0, 0, null, ALLOWED, "username");

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(1);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "username"));

        Pageable negative = PageRequestHelper.toPageable(-5, -3, "  ", ALLOWED, "username");
        assertThat(negative.getPageNumber()).isZero();
        assertThat(negative.getPageSize()).isEqualTo(1);
    }

    @Test
    void toPageableClampsSizeAboveMax() {
        Pageable pageable = PageRequestHelper.toPageable(1, 500, "id,asc", ALLOWED, "username");

        assertThat(pageable.getPageSize()).isEqualTo(PageRequestHelper.DEFAULT_MAX_PAGE_SIZE);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void parseSortFallsBackToDefaultOnDisallowedProperty() {
        Sort sort = PageRequestHelper.parseSort("password,desc", ALLOWED, "username");

        assertThat(sort).isEqualTo(Sort.by(Sort.Direction.DESC, "username"));
    }

    @Test
    void parseSortDefaultsToAscWhenDirectionOmittedOrInvalid() {
        assertThat(PageRequestHelper.parseSort("email", ALLOWED, "username"))
                .isEqualTo(Sort.by(Sort.Direction.ASC, "email"));
        assertThat(PageRequestHelper.parseSort("email,invalid", ALLOWED, "username"))
                .isEqualTo(Sort.by(Sort.Direction.ASC, "email"));
    }

    @Test
    void pagedResponseFromMapsContentAndReturnsOneIndexedPage() {
        Page<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(2, 5), 12);

        PagedResponse<String> response = PagedResponse.from(page, String::toUpperCase);

        assertThat(response.items()).containsExactly("A", "B");
        assertThat(response.page()).isEqualTo(3);
        assertThat(response.size()).isEqualTo(5);
        assertThat(response.totalElements()).isEqualTo(12L);
        assertThat(response.totalPages()).isEqualTo(3);
    }
}
