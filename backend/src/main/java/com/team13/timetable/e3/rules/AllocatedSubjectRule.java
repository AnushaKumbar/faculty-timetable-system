package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.RequiredHours;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Ensures every scheduled division and subject pair exists in the current HOD allocation. */
public final class AllocatedSubjectRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        Set<Pair> allocations = new HashSet<>();
        for (RequiredHours row : timetable.requiredHours()) allocations.add(new Pair(row.divisionId(), row.subjectId()));
        Set<Integer> configuredYears = timetable.requiredHours().stream().map(RequiredHours::yearNo).collect(java.util.stream.Collectors.toSet());
        return timetable.entries().stream()
                .filter(entry -> configuredYears.contains(entry.yearNo())
                        && !allocations.contains(new Pair(entry.section().id(), entry.subject().id())))
                .map(entry -> new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), null,
                        entry.section().id(), "SUBJECT", entry.subject().id(), entry.dayNo(), entry.periodNo(),
                        "Subject " + entry.subject().code() + " is not allocated to division " + entry.section().code() + " by the HOD."))
                .toList();
    }

    private record Pair(long divisionId, long subjectId) { }
}
