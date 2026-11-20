package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class RoomCapacityRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        timetable.entries().stream()
                .filter(entry -> entry.room().capacity() < entry.section().strength())
                .forEach(entry -> violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "ROOM", entry.room().id(), entry.dayNo(), entry.periodNo(),
                        "Room " + entry.room().code() + " capacity " + entry.room().capacity()
                                + " is below division strength " + entry.section().strength() + ".")));
        return List.copyOf(violations);
    }
}
