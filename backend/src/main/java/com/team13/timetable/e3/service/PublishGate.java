package com.team13.timetable.e3.service;

import com.team13.timetable.e3.domain.ValidationReport;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.exception.PublishBlockedException;

import java.util.ArrayList;
import java.util.List;

public final class PublishGate {
    public void check(PublishContext context) {
        List<String> reasons = new ArrayList<>();
        if (context == null) {
            throw new PublishBlockedException(List.of("Publication context is missing."));
        }
        ValidationReport report = context.combinedValidation();
        if (report == null) {
            reasons.add("Combined validation is missing.");
        } else {
            if (!report.failedRuleIds().isEmpty()) {
                reasons.add("Validation rules failed: " + String.join(", ", report.failedRuleIds()) + ".");
            }
            for (Violation violation : report.violations()) {
                if (violation.severity() == com.team13.timetable.e3.domain.ViolationSeverity.HARD) {
                    reasons.add(violation.rule() + ": " + violation.message());
                }
            }
        }
        if (!context.validationFresh()) reasons.add("Combined validation is stale.");
        if (!context.allYearsSubmitted()) reasons.add("All four years must be SUBMITTED.");
        if (context.anyYearNeedsRevalidation()) reasons.add("A year still needs revalidation.");
        if (!context.hodApprovalPresent()) reasons.add("HOD approval is missing.");
        if (!reasons.isEmpty()) throw new PublishBlockedException(reasons);
    }
}
