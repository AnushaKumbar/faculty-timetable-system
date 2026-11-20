package com.team13.timetable.common.dto;

import com.team13.timetable.e3.domain.ValidationReport;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public record ValidationResponseDto(boolean valid, Instant checkedAt, Set<String> failedRuleIds, List<ViolationDto> violations) {
    public ValidationResponseDto { failedRuleIds = Set.copyOf(failedRuleIds); violations = List.copyOf(violations); }
    public static ValidationResponseDto from(ValidationReport report) {
        return new ValidationResponseDto(report.isValid(), report.checkedAt(), report.failedRuleIds(), report.violations().stream()
                .map(v -> new ViolationDto(v.rule(), v.severity().name(), v.yearNo(), v.otherYearNo(), v.divisionId(),
                        v.resourceType(), v.resourceId(), v.dayNo(), v.periodNo(), v.message())).toList());
    }
    public record ViolationDto(String rule, String severity, int yearNo, Integer otherYearNo, Long divisionId,
                               String resourceType, Long resourceId, Integer dayNo, Integer periodNo, String message) { }
}
