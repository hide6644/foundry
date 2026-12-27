package dev.foundry.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = MaxFileSizeValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxFileSize {

    long max() default 2L;

    String unitSign() default "M";

    String message() default "{common.validator.constraints.MaxFileSize.message}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
