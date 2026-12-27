package dev.foundry.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CustomValidatorsTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Test
    void strongPasswordAcceptsStrongValuesAndRejectsWeakOrShortOnes() {
        assertThat(validator.validate(new PasswordBean("StrongPass123!"))).isEmpty();
        assertThat(validator.validate(new PasswordBean(null))).isEmpty();

        assertThat(validator.validate(new PasswordBean("short9!"))).hasSize(1);
        assertThat(validator.validate(new PasswordBean("aaaaaaaaaa"))).hasSize(1);
        assertThat(validator.validate(new PasswordBean("Password123"))).hasSize(1);
        assertThat(validator.validate(new PasswordBean("1234567890"))).hasSize(1);
        assertThat(validator.validate(new PasswordBean("administrator"))).hasSize(1);
        assertThat(validator.validate(new PasswordBean("Password123")))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password is too weak or commonly used");
    }

    @Test
    void usernamePatternAcceptsWhitelistAndRejectsDisallowedSymbolsOrLengths() {
        assertThat(validator.validate(new UsernameBean("abc"))).isEmpty();
        assertThat(validator.validate(new UsernameBean("user_name.01-test"))).isEmpty();
        assertThat(validator.validate(new UsernameBean("a".repeat(32)))).isEmpty();

        assertThat(validator.validate(new UsernameBean("ab"))).hasSize(1);
        assertThat(validator.validate(new UsernameBean("a".repeat(33)))).hasSize(1);
        assertThat(validator.validate(new UsernameBean("user!name")))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("must contain only letters, digits, dots, underscores, or hyphens");
        assertThat(validator.validate(new UsernameBean("あいう"))).hasSize(1);
    }

    @Test
    void assertTrueConfirmPasswordCheckValidatesEquality() {
        assertThat(validator.validate(new ConfirmPasswordBean("StrongPass123!", "StrongPass123!"))).isEmpty();

        Set<ConstraintViolation<ConfirmPasswordBean>> violations = validator.validate(
                new ConfirmPasswordBean("Different123!", "StrongPass123!")
        );
        assertThat(violations).hasSize(1);
        ConstraintViolation<ConfirmPasswordBean> violation = violations.iterator().next();
        assertThat(violation.getPropertyPath().toString()).isEqualTo("confirmPasswordValid");
        assertThat(violation.getMessage()).isEqualTo("must match the password");
    }

    private record PasswordBean(@StrongPassword String password) {
    }

    private record UsernameBean(
            @Size(min = 3, max = 32)
            @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "{foundry.validation.Username.message}")
            String username
    ) {
    }

    private record ConfirmPasswordBean(String confirmPassword, String password) {
        @JsonIgnore
        @AssertTrue(message = "{foundry.validation.ConfirmPassword.message}")
        public boolean isConfirmPasswordValid() {
            return Objects.equals(password, confirmPassword);
        }
    }
}
