package dev.foundry.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

class SpecificationUtilsTest {

    @Test
    void escapeLikeEscapesBackslashPercentAndUnderscore() {
        assertThat(SpecificationUtils.escapeLike("a\\b%c_d")).isEqualTo("a\\\\b\\%c\\_d");
        assertThat(SpecificationUtils.escapeLike("plain")).isEqualTo("plain");
        assertThat(SpecificationUtils.escapeLike(null)).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void notDeletedAddsIsNullOnDeletedAt() {
        Root<Object> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path<Object> deletedAtPath = mock(Path.class);
        Predicate isNullPredicate = mock(Predicate.class);

        when(root.get("deletedAt")).thenReturn(deletedAtPath);
        when(cb.isNull(deletedAtPath)).thenReturn(isNullPredicate);

        Specification<Object> spec = SpecificationUtils.notDeleted();
        assertThat(spec.toPredicate(root, query, cb)).isSameAs(isNullPredicate);
        verify(cb).isNull(deletedAtPath);
    }

    @Test
    @SuppressWarnings("unchecked")
    void likeIgnoreCaseContainsReturnsConjunctionForBlankKeyword() {
        Root<Object> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Predicate conjunction = mock(Predicate.class);
        when(cb.conjunction()).thenReturn(conjunction);

        assertThat(SpecificationUtils.likeIgnoreCaseContains("username", null).toPredicate(root, query, cb))
                .isSameAs(conjunction);
        assertThat(SpecificationUtils.likeIgnoreCaseContains("username", "   ").toPredicate(root, query, cb))
                .isSameAs(conjunction);
    }

    @Test
    @SuppressWarnings("unchecked")
    void likeIgnoreCaseContainsEscapesAndLowercasesKeyword() {
        Root<Object> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path<String> fieldPath = mock(Path.class);
        Expression<String> lowerExpr = mock(Expression.class);
        Predicate likePredicate = mock(Predicate.class);

        when(root.<String>get("username")).thenReturn(fieldPath);
        when(cb.lower(fieldPath)).thenReturn(lowerExpr);
        when(cb.like(lowerExpr, "%a\\_\\%b\\%%", SpecificationUtils.LIKE_ESCAPE_CHAR)).thenReturn(likePredicate);

        Specification<Object> spec = SpecificationUtils.likeIgnoreCaseContains("username", "  A_%B%  ");
        assertThat(spec.toPredicate(root, query, cb)).isSameAs(likePredicate);
        verify(cb).like(lowerExpr, "%a\\_\\%b\\%%", SpecificationUtils.LIKE_ESCAPE_CHAR);
    }
}
