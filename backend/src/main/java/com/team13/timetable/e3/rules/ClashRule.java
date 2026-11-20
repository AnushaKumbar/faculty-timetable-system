package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shared hash-based clash detection. Concrete rules only choose the occupied resource key. */
public abstract class ClashRule implements ValidationRule {

    @Override
    public final List<Violation> validate(Timetable timetable) {
        Map<SlotKey, List<TimetableEntry>> occupied = new HashMap<>();
        List<Violation> violations = new ArrayList<>();
        for (TimetableEntry entry : timetable.entries()) {
            ResourceKey resource = resourceKey(entry);
            SlotKey slot = new SlotKey(resource, entry.dayNo(), entry.periodNo());
            List<TimetableEntry> earlier = occupied.computeIfAbsent(slot, ignored -> new ArrayList<>());
            if (earlier.stream().anyMatch(other -> other == entry)) {
                continue;
            }
            for (TimetableEntry other : earlier) {
                Integer otherYear = other.yearNo() == entry.yearNo() ? null : other.yearNo();
                violations.add(new Violation(ruleId(), ViolationSeverity.HARD, entry.yearNo(), otherYear,
                        entry.section().id(), resource.type(), resource.id(), entry.dayNo(), entry.periodNo(),
                        resource.type() + " " + resource.id() + " is booked by Year " + other.yearNo()
                                + " and Year " + entry.yearNo() + " at the same slot."));
            }
            earlier.add(entry);
        }
        return List.copyOf(violations);
    }

    protected abstract ResourceKey resourceKey(TimetableEntry entry);

    protected record ResourceKey(String type, long id) {
    }

    private record SlotKey(ResourceKey resource, int dayNo, int periodNo) {
    }
}
