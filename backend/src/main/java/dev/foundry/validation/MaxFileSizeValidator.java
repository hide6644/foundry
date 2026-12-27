package dev.foundry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;
import org.springframework.web.multipart.MultipartFile;

public class MaxFileSizeValidator implements ConstraintValidator<MaxFileSize, MultipartFile> {

    private long maxBytes;

    @Override
    public void initialize(MaxFileSize constraintAnnotation) {
        long multiplier = switch (constraintAnnotation.unitSign().toUpperCase(Locale.ROOT)) {
            case "", "B" -> 1L;
            case "K" -> 1024L;
            case "M" -> 1024L * 1024L;
            default -> throw new IllegalArgumentException("Unsupported unitSign: " + constraintAnnotation.unitSign());
        };
        this.maxBytes = constraintAnnotation.max() * multiplier;
    }

    @Override
    public boolean isValid(MultipartFile value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return value.getSize() <= maxBytes;
    }
}
