package dev.template.app.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Domain model, deliberately independent of the OpenAPI-generated payload classes.
 * Converted to {@code rest.payload} DTOs by the MapStruct mappers in {@code rest.mapper}.
 */
public record Todo(
        long id,
        String title,
        boolean completed,
        Priority priority,
        LocalDate dueDate,
        List<String> tags,
        OffsetDateTime createdAt) {
}
