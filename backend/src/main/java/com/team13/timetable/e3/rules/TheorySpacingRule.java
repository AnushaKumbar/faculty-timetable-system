package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.SessionBlockPolicy;
import com.team13.timetable.e3.domain.SubjectKind;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A division cannot have adjacent theory periods for the same subject; labs use their three-period block. */
public final class TheorySpacingRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        Map<SubjectDay, List<TimetableEntry>> groups = new HashMap<>();
        timetable.entries().stream().filter(entry -> entry.subject().kind() == SubjectKind.THEORY)
                .forEach(entry -> groups.computeIfAbsent(new SubjectDay(entry.yearNo(), entry.section().id(),
                        entry.subject().id(), entry.dayNo()), ignored -> new ArrayList<>()).add(entry));

        List<Violation> violations = new ArrayList<>();
        for (List<TimetableEntry> entries : groups.values()) {
            List<TimetableEntry> ordered = entries.stream().sorted(Comparator.comparingInt(TimetableEntry::periodNo)).toList();
            for (int index = 1; index < ordered.size(); index++) {
                TimetableEntry previous = ordered.get(index - 1);
                TimetableEntry current = ordered.get(index);
                if (SessionBlockPolicy.consecutiveSessionsConflict(SubjectKind.THEORY, previous.dayNo(),
                        previous.periodNo(), 1, current.dayNo(), current.periodNo(), 1)) {
                    violations.add(new Violation(ruleId(), ViolationSeverity.HARD, current.yearNo(), null,
                            current.section().id(), "SUBJECT", current.subject().id(), current.dayNo(), current.periodNo(),
                            "Theory subject " + current.subject().code() + " cannot occupy consecutive periods on the same day."));
                }
            }
        }
        return List.copyOf(violations);
    }

    private record SubjectDay(int yearNo, long divisionId, long subjectId, int dayNo) { }
}
