package com.team13.timetable.e3.service;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.ValidationReport;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.rules.AvailabilityRule;
import com.team13.timetable.e3.rules.AllocatedSubjectRule;
import com.team13.timetable.e3.rules.CalendarBoundsRule;
import com.team13.timetable.e3.rules.ConsecutivePeriodsRule;
import com.team13.timetable.e3.rules.FacultyClashRule;
import com.team13.timetable.e3.rules.FacultyEligibilityRule;
import com.team13.timetable.e3.rules.LabRoomRule;
import com.team13.timetable.e3.rules.NonTeachingPeriodRule;
import com.team13.timetable.e3.rules.RequiredHoursRule;
import com.team13.timetable.e3.rules.RoomCapacityRule;
import com.team13.timetable.e3.rules.RoomClashRule;
import com.team13.timetable.e3.rules.SectionClashRule;
import com.team13.timetable.e3.rules.TheorySpacingRule;
import com.team13.timetable.e3.rules.ValidationRule;
import com.team13.timetable.e3.rules.WorkloadRule;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Runs the same independent rule objects over an individual or merged timetable. */
public final class ValidationEngine {
    private final List<ValidationRule> rules;

    public ValidationEngine() {
        this(List.of(new FacultyClashRule(), new RoomClashRule(), new SectionClashRule(),
                new WorkloadRule(), new AllocatedSubjectRule(), new RequiredHoursRule(), new LabRoomRule(), new RoomCapacityRule(),
                new AvailabilityRule(), new FacultyEligibilityRule(), new NonTeachingPeriodRule(),
                new CalendarBoundsRule(), new ConsecutivePeriodsRule(), new TheorySpacingRule()));
    }

    public ValidationEngine(List<ValidationRule> rules) {
        if (rules == null || rules.stream().anyMatch(rule -> rule == null)) {
            throw new IllegalArgumentException("Validation rules cannot be null.");
        }
        this.rules = List.copyOf(rules);
    }

    public ValidationReport validateYear(Timetable timetable) {
        return validate(timetable);
    }

    /** Validates slot-level rules while a coordinator is still filling a draft timetable. */
    public ValidationReport validateYearDraft(Timetable timetable) {
        return validate(timetable, false);
    }

    public ValidationReport validateCombined(Timetable mergedTimetable) {
        return validate(mergedTimetable);
    }

    private ValidationReport validate(Timetable timetable) {
        return validate(timetable, true);
    }

    private ValidationReport validate(Timetable timetable, boolean requireCompleteness) {
        if (timetable == null) {
            throw new IllegalArgumentException("Timetable is required for validation.");
        }
        List<Violation> violations = new ArrayList<>();
        Set<String> failedRules = new LinkedHashSet<>();
        for (ValidationRule rule : rules) {
            // Weekly-hour completeness is a submission condition. Drafts are built slot by slot.
            if (!requireCompleteness && rule instanceof RequiredHoursRule) continue;
            try {
                List<Violation> ruleViolations = rule.validate(timetable);
                if (ruleViolations == null) {
                    failedRules.add(rule.ruleId());
                } else {
                    violations.addAll(ruleViolations);
                }
            } catch (RuntimeException unexpected) {
                // A broken rule must not hide findings from the remaining independent rules.
                failedRules.add(rule.ruleId());
            }
        }
        return new ValidationReport(violations, failedRules, Instant.now());
    }
}
