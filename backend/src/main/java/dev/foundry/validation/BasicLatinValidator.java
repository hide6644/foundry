package dev.foundry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class BasicLatinValidator implements ConstraintValidator<BasicLatin, String> {

    private static final Pattern PATTERN = Pattern.compile("[\\p{InBasicLatin}]*");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return PATTERN.matcher(value).matches();
    }
}
