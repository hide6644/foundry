package dev.foundry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

public class CompareStringsValidator implements ConstraintValidator<CompareStrings, Object> {

    private String[] propertyNames;
    private StringComparisonMode comparisonMode;
    private String message;

    @Override
    public void initialize(CompareStrings constraintAnnotation) {
        this.propertyNames = constraintAnnotation.propertyNames();
        this.comparisonMode = constraintAnnotation.comparisonMode();
        this.message = constraintAnnotation.message();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (value == null || propertyNames == null || propertyNames.length < 2) {
            return true;
        }

        BeanWrapper wrapper = PropertyAccessorFactory.forBeanPropertyAccess(value);
        List<String> values = new ArrayList<>(propertyNames.length);
        for (String propertyName : propertyNames) {
            Object propertyValue = wrapper.getPropertyValue(propertyName);
            values.add(propertyValue == null ? "" : propertyValue.toString());
        }

        boolean valid = evaluate(values);
        if (!valid) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode(propertyNames[0])
                    .addConstraintViolation();
        }
        return valid;
    }

    private boolean evaluate(List<String> values) {
        String first = values.getFirst();
        return switch (comparisonMode) {
            case EQUAL -> values.stream().allMatch(first::equals);
            case EQUAL_IGNORE_CASE -> values.stream().allMatch(first::equalsIgnoreCase);
            case NOT_EQUAL -> values.stream().distinct().count() == values.size();
            case NOT_EQUAL_IGNORE_CASE -> values.stream()
                    .map(String::toLowerCase)
                    .distinct()
                    .count() == values.size();
        };
    }
}
