package dev.foundry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class HiraganaValidator implements ConstraintValidator<Hiragana, String> {

    private static final Pattern PATTERN = Pattern.compile("[\\p{InHiragana}]*");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return PATTERN.matcher(value).matches();
    }
}
