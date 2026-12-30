package dev.foundry.validation;

import dev.foundry.config.AppProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;
import java.util.Set;
import org.hibernate.validator.constraintvalidation.HibernateConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    private static final int DEFAULT_MIN_LENGTH = 10;

    private static final Set<String> WEAK_PASSWORDS = Set.of(
            "password123",
            "password1234",
            "password123!",
            "1234567890",
            "12345678901",
            "123456789012",
            "0123456789",
            "9876543210",
            "qwertyuiop",
            "qwerty1234",
            "qwerty12345",
            "abcdefghij",
            "administrator",
            "admin12345",
            "admin123456",
            "welcome123",
            "letmein123",
            "iloveyou123",
            "passw0rd123",
            "changeme123",
            "default123",
            "foundry123"
    );

    private int minLength = DEFAULT_MIN_LENGTH;

    public StrongPasswordValidator() {
    }

    @Autowired(required = false)
    public void setAppProperties(AppProperties appProperties) {
        if (appProperties != null
                && appProperties.security() != null
                && appProperties.security().passwordMinLength() > 0) {
            this.minLength = appProperties.security().passwordMinLength();
        }
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (value.length() < minLength) {
            context.disableDefaultConstraintViolation();
            context.unwrap(HibernateConstraintValidatorContext.class)
                    .addMessageParameter("min", minLength);
            context.buildConstraintViolationWithTemplate("{foundry.validation.PasswordMinLength.message}")
                    .addConstraintViolation();
            return false;
        }
        if (value.chars().distinct().count() <= 1) {
            return false;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        return !WEAK_PASSWORDS.contains(lower);
    }
}
