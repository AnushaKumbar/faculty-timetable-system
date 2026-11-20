package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.RoomKind;
import com.team13.timetable.e3.domain.SubjectKind;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.List;

public final class LabRoomRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        List<Violation> violations = new ArrayList<>();
        timetable.entries().stream()
                .filter(entry -> entry.subject().kind() == SubjectKind.LAB && entry.room().kind() != RoomKind.LAB)
                .forEach(entry -> violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "ROOM", entry.room().id(), entry.dayNo(), entry.periodNo(),
                        "Lab subject " + entry.subject().code() + " must use a laboratory room.")));
        return List.copyOf(violations);
    }
}
