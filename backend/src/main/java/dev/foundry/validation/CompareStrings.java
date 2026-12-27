package dev.foundry.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = CompareStringsValidator.class)
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface CompareStrings {

    String[] propertyNames();

    StringComparisonMode comparisonMode() default StringComparisonMode.EQUAL;

    String message() default "{common.validator.constraints.Equal.message}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
