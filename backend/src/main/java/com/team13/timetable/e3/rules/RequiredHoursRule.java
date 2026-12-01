package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.RequiredHours;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RequiredHoursRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        Map<SubjectDivisionKey, Integer> assigned = new HashMap<>();
        for (TimetableEntry entry : timetable.entries()) {
            assigned.merge(new SubjectDivisionKey(entry.yearNo(), entry.section().id(), entry.subject().id()),
                    1, Integer::sum);
        }
        List<Violation> violations = new ArrayList<>();
        for (RequiredHours required : timetable.requiredHours()) {
            int actual = assigned.getOrDefault(
                    new SubjectDivisionKey(required.yearNo(), required.divisionId(), required.subjectId()), 0);
            if (actual != required.weeklyHours()) {
                violations.add(new Violation(ruleId(), ViolationSeverity.HARD, required.yearNo(), null,
                        required.divisionId(), "SUBJECT", required.subjectId(), null, null,
                        "Subject " + required.subjectId() + " for division " + required.divisionId()
                                + " requires " + required.weeklyHours() + " periods per week but has " + actual + " assigned."));
            }
        }
        return List.copyOf(violations);
    }

    private record SubjectDivisionKey(int yearNo, long divisionId, long subjectId) {
    }
}
