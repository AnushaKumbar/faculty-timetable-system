package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.FacultySlot;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class AvailabilityRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        timetable.entries().stream()
                .filter(entry -> timetable.unavailableSlots().contains(
                        new FacultySlot(entry.faculty().id(), entry.dayNo(), entry.periodNo())))
                .forEach(entry -> violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "FACULTY", entry.faculty().id(), entry.dayNo(), entry.periodNo(),
                        "Faculty " + entry.faculty().code() + " is unavailable at this slot.")));
        return List.copyOf(violations);
    }
}
