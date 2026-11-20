package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.NonTeachingSlot;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class NonTeachingPeriodRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        timetable.entries().stream()
                .filter(entry -> timetable.nonTeachingSlots().contains(
                        new NonTeachingSlot(entry.dayNo(), entry.periodNo())))
                .forEach(entry -> violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "TERM_SLOT", null, entry.dayNo(), entry.periodNo(),
                        "Teaching is not allowed during a configured non-teaching period.")));
        return List.copyOf(violations);
    }
}
