package dev.foundry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class KatakanaValidator implements ConstraintValidator<Katakana, String> {

    private static final Pattern PATTERN = Pattern.compile("[\\p{InKatakana}]*");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return PATTERN.matcher(value).matches();
    }
}
