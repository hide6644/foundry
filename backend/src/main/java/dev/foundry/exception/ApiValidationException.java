package dev.foundry.exception;

import dev.foundry.dto.response.FieldErrorDetail;
import java.util.List;

public class ApiValidationException extends RuntimeException {

    private final List<FieldErrorDetail> fieldErrors;

    public ApiValidationException(List<FieldErrorDetail> fieldErrors) {
        this(null, fieldErrors);
    }

    public ApiValidationException(String message, List<FieldErrorDetail> fieldErrors) {
        super(message);
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<FieldErrorDetail> getFieldErrors() {
        return fieldErrors;
    }
}
