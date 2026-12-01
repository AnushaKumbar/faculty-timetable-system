package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Enforces configured block lengths for each division's subject sessions. */
public final class ConsecutivePeriodsRule implements ValidationRule {
    @Override
    public List<Violation> validate(Timetable timetable) {
        Map<Group, List<TimetableEntry>> groups = new HashMap<>();
        timetable.entries().forEach(entry -> groups.computeIfAbsent(
                new Group(entry.yearNo(), entry.section().id(), entry.subject().id(), entry.dayNo()),
                ignored -> new ArrayList<>()).add(entry));

        List<Violation> violations = new ArrayList<>();
        for (Map.Entry<Group, List<TimetableEntry>> grouped : groups.entrySet()) {
            List<TimetableEntry> entries = grouped.getValue().stream()
                    .sorted(Comparator.comparingInt(TimetableEntry::periodNo)).toList();
            int index = 0;
            while (index < entries.size()) {
                TimetableEntry first = entries.get(index);
                int required = first.subject().requiredConsecutivePeriods();
                boolean completeBlock = true;
                for (int offset = 0; offset < required; offset++) {
                    int blockIndex = index + offset;
                    if (blockIndex >= entries.size() || entries.get(blockIndex).periodNo() != first.periodNo() + offset
                            || entries.get(blockIndex).subject().requiredConsecutivePeriods() != required) {
                        completeBlock = false;
                        break;
                    }
                }
                if (!completeBlock) {
                    violations.add(new Violation(ruleId(), ViolationSeverity.HARD, first.yearNo(), null,
                            first.section().id(), "SUBJECT", first.subject().id(), first.dayNo(), first.periodNo(),
                            "Subject " + first.subject().code() + " must be scheduled in consecutive blocks of " + required + " periods."));
                    index++;
                } else {
                    index += required;
                }
            }
        }
        return List.copyOf(violations);
    }

    private record Group(int yearNo, long divisionId, long subjectId, int dayNo) { }
}
