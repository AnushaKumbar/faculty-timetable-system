package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.EligibilityPair;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class FacultyEligibilityRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        timetable.entries().stream()
                .filter(entry -> !timetable.eligibility().contains(
                        new EligibilityPair(entry.faculty().id(), entry.subject().id())))
                .forEach(entry -> violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "FACULTY", entry.faculty().id(), entry.dayNo(), entry.periodNo(),
                        "Faculty " + entry.faculty().code() + " is not eligible to teach " + entry.subject().code() + ".")));
        return List.copyOf(violations);
    }
}
