package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class CalendarBoundsRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        for (TimetableEntry entry : timetable.entries()) {
            if (entry.dayNo() > timetable.workingDays() || entry.periodNo() > timetable.periodsPerDay()) {
                violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "TERM_SLOT", null, entry.dayNo(), entry.periodNo(),
                        "Entry is outside the configured working days or periods per day."));
            }
        }
        return List.copyOf(violations);
    }
}
