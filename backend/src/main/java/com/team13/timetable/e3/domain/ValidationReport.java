package com.team13.timetable.e3.domain;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record ValidationReport(List<Violation> violations, Set<String> failedRuleIds, Instant checkedAt) {
    public ValidationReport {
        violations = List.copyOf(violations);
        failedRuleIds = Set.copyOf(failedRuleIds);
    }

    public boolean isValid() {
        return violations.isEmpty() && failedRuleIds.isEmpty();
    }
}
