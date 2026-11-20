package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Faculty;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WorkloadRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        Map<Long, Integer> hoursByFaculty = new HashMap<>();
        Map<Long, TimetableEntry> firstEntryByFaculty = new HashMap<>();
        for (TimetableEntry entry : timetable.entries()) {
            hoursByFaculty.merge(entry.faculty().id(), 1, Integer::sum);
            firstEntryByFaculty.putIfAbsent(entry.faculty().id(), entry);
        }
        List<Violation> violations = new ArrayList<>();
        for (Faculty faculty : timetable.faculty()) {
            int assigned = hoursByFaculty.getOrDefault(faculty.id(), 0);
            if (assigned > faculty.maxWeeklyHours()) {
                TimetableEntry entry = firstEntryByFaculty.get(faculty.id());
                int year = entry == null ? timetable.targetYear() : entry.yearNo();
                violations.add(new Violation(ruleId(), ViolationSeverity.HARD, year, null,
                        entry == null ? null : entry.section().id(), "FACULTY", faculty.id(), null, null,
                        faculty.code() + " has " + assigned + " weekly hours; maximum is "
                                + faculty.maxWeeklyHours() + "."));
            }
        }
        return List.copyOf(violations);
    }
}
