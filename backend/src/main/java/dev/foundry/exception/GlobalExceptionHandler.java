package dev.foundry.exception;

import dev.foundry.dto.response.ErrorResponse;
import dev.foundry.dto.response.FieldErrorDetail;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageSource messageSource;

    public GlobalExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        List<FieldErrorDetail> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorDetail(
                        "confirmPasswordValid".equals(error.getField()) ? "confirmPassword" : error.getField(),
                        error.getCode() != null ? error.getCode() : "INVALID",
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "Invalid value"
                ))
                .sorted(Comparator.comparing(FieldErrorDetail::field)
                        .thenComparing(FieldErrorDetail::message))
                .toList();

        String message = resolveMessage("errors.validation", locale, "Validation failed.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("VALIDATION_ERROR", message, fieldErrors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        List<FieldErrorDetail> fieldErrors = ex.getConstraintViolations().stream()
                .map(violation -> new FieldErrorDetail(
                        violation.getPropertyPath().toString(),
                        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
                        violation.getMessage()
                ))
                .sorted(Comparator.comparing(FieldErrorDetail::field)
                        .thenComparing(FieldErrorDetail::message))
                .toList();

        String message = resolveMessage("errors.validation", locale, "Validation failed.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("VALIDATION_ERROR", message, fieldErrors));
    }

    @ExceptionHandler(ApiValidationException.class)
    public ResponseEntity<ErrorResponse> handleApiValidation(ApiValidationException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = StringUtils.hasText(ex.getMessage())
                ? ex.getMessage()
                : resolveMessage("errors.validation", locale, "Validation failed.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("VALIDATION_ERROR", message, ex.getFieldErrors()));
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidToken(InvalidTokenException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage(ex.getMessageKey(), locale, "Invalid or expired token.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("INVALID_TOKEN", message));
    }

    @ExceptionHandler(InvalidPasswordException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPassword(InvalidPasswordException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage(ex.getMessageKey(), locale, "Current password does not match.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse(
                "INVALID_PASSWORD",
                message,
                List.of(new FieldErrorDetail("currentPassword", "INVALID_PASSWORD", message))
        ));
    }

    @ExceptionHandler(FileProcessingException.class)
    public ResponseEntity<ErrorResponse> handleFileProcessing(FileProcessingException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage(ex.getMessageKey(), locale, "Failed to process file.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("FILE_PROCESSING_ERROR", message));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.fileTooLarge", locale, "File size must be 2MB or less.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse(
                "VALIDATION_ERROR",
                message,
                List.of(new FieldErrorDetail("file", "FILE_TOO_LARGE", message))
        ));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.fileRequired", locale, "Required file part is missing.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse(
                "VALIDATION_ERROR",
                message,
                List.of(new FieldErrorDetail(ex.getRequestPartName(), "FILE_REQUIRED", message))
        ));
    }

    @ExceptionHandler({ResourceNotFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String key = ex instanceof ResourceNotFoundException rnfe ? rnfe.getMessageKey() : "errors.notFound";
        String message = resolveMessage(key, locale, "Resource not found.");
        return jsonError(HttpStatus.NOT_FOUND, new ErrorResponse("NOT_FOUND", message));
    }

    @ExceptionHandler({
            OptimisticLockConflictException.class,
            ObjectOptimisticLockingFailureException.class,
            OptimisticLockException.class
    })
    public ResponseEntity<ErrorResponse> handleOptimisticLockConflict(Exception ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String key = ex instanceof OptimisticLockConflictException olce ? olce.getMessageKey() : "errors.conflict";
        String message = resolveMessage(
                key,
                locale,
                "The resource was modified by another request. Please reload and try again."
        );
        return jsonError(HttpStatus.CONFLICT, new ErrorResponse("OPTIMISTIC_LOCK_CONFLICT", message));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.badRequest", locale, "Invalid request.");
        return jsonError(HttpStatus.BAD_REQUEST, new ErrorResponse("BAD_REQUEST", message));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.methodNotAllowed", locale, "HTTP method not allowed.");
        return jsonError(HttpStatus.METHOD_NOT_ALLOWED, new ErrorResponse("METHOD_NOT_ALLOWED", message));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String code;
        String messageKey;
        if (ex instanceof DisabledException) {
            code = "ACCOUNT_DISABLED";
            messageKey = "loginForm.accountDisabled";
        } else if (ex instanceof LockedException) {
            code = "ACCOUNT_LOCKED";
            messageKey = "loginForm.accountLocked";
        } else if (ex instanceof AccountExpiredException) {
            code = "ACCOUNT_EXPIRED";
            messageKey = "loginForm.accountExpired";
        } else if (ex instanceof CredentialsExpiredException) {
            code = "CREDENTIALS_EXPIRED";
            messageKey = "loginForm.credentialsExpired";
        } else {
            code = "BAD_CREDENTIALS";
            messageKey = "loginForm.badCredentials";
        }
        String message = resolveMessage(messageKey, locale, "Authentication failed.");
        return jsonError(HttpStatus.UNAUTHORIZED, new ErrorResponse(code, message));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.forbidden", locale, "Access denied.");
        return jsonError(HttpStatus.FORBIDDEN, new ErrorResponse("FORBIDDEN", message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        Locale locale = LocaleContextHolder.getLocale();
        String message = resolveMessage("errors.internal", locale, "An unexpected error occurred.");
        return jsonError(HttpStatus.INTERNAL_SERVER_ERROR, new ErrorResponse("INTERNAL_ERROR", message));
    }

    private ResponseEntity<ErrorResponse> jsonError(HttpStatus status, ErrorResponse body) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    private String resolveMessage(String key, Locale locale, String fallback) {
        return messageSource.getMessage(key, null, fallback, locale);
    }
}
