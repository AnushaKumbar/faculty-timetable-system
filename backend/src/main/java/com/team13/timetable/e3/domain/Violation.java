package com.team13.timetable.e3.domain;

import java.util.Objects;

public record Violation(String rule, ViolationSeverity severity, int yearNo, Integer otherYearNo,
                        Long divisionId, String resourceType, Long resourceId,
                        Integer dayNo, Integer periodNo, String message) {
    public Violation {
        if (rule == null || rule.isBlank() || yearNo < 1 || yearNo > 4 || message == null || message.isBlank()) {
            throw new IllegalArgumentException("Violation needs a rule, valid year and message.");
        }
        Objects.requireNonNull(severity, "Violation severity is required.");
        if (otherYearNo != null && (otherYearNo < 1 || otherYearNo > 4)) {
            throw new IllegalArgumentException("Other year must be between 1 and 4.");
        }
    }
}
