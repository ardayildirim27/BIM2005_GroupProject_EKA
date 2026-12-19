package edu.bim2005.inventory.validation;

import edu.bim2005.inventory.annotation.NotBlank;
import edu.bim2005.inventory.annotation.Range;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

/**
 * Uses reflection to inspect {@link NotBlank} and {@link Range} annotations
 * on Java record components and reports all validation errors.
 */
public final class EntityValidator {

    private EntityValidator() {
    }

    public static void validate(Object entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Entity cannot be null.");
        }

        Class<?> type = entity.getClass();
        if (!type.isRecord()) {
            return;
        }

        List<String> errors = new ArrayList<>();
        for (RecordComponent component : type.getRecordComponents()) {
            try {
                Object value = component.getAccessor().invoke(entity);

                if (component.isAnnotationPresent(NotBlank.class)) {
                    NotBlank annotation = component.getAnnotation(NotBlank.class);
                    if (value == null || value.toString().isBlank()) {
                        errors.add(component.getName() + ": " + annotation.message());
                    }
                }

                if (component.isAnnotationPresent(Range.class) && value instanceof Number number) {
                    Range annotation = component.getAnnotation(Range.class);
                    double numericValue = number.doubleValue();
                    if (numericValue < annotation.min() || numericValue > annotation.max()) {
                        errors.add(component.getName() + ": " + annotation.message()
                                + " (allowed: " + annotation.min() + " to " + annotation.max() + ")");
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Failed to validate component " + component.getName(), e);
            }
        }

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Validation failed: " + String.join("; ", errors));
        }
    }
}
