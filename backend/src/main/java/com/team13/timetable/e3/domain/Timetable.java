package com.team13.timetable.e3.domain;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable input to the independent E3 rules. Earlier-year fixed entries may be included. */
public final class Timetable {
    private final int targetYear;
    private final List<TimetableEntry> entries;
    private final List<Faculty> faculty;
    private final List<RequiredHours> requiredHours;
    private final Set<FacultySlot> unavailableSlots;
    private final Set<NonTeachingSlot> nonTeachingSlots;
    private final Set<EligibilityPair> eligibility;
    private final int workingDays;
    private final int periodsPerDay;

    public Timetable(int targetYear, List<TimetableEntry> entries, List<Faculty> faculty,
                     List<RequiredHours> requiredHours, Set<FacultySlot> unavailableSlots,
                     Set<NonTeachingSlot> nonTeachingSlots, Set<EligibilityPair> eligibility,
                     int workingDays, int periodsPerDay) {
        if (targetYear < 1 || targetYear > 4 || workingDays < 1 || workingDays > 7 || periodsPerDay < 1) {
            throw new IllegalArgumentException("Timetable needs a valid year and calendar dimensions.");
        }
        this.targetYear = targetYear;
        this.entries = List.copyOf(Objects.requireNonNull(entries, "Entries are required."));
        this.faculty = List.copyOf(Objects.requireNonNull(faculty, "Faculty list is required."));
        this.requiredHours = List.copyOf(Objects.requireNonNull(requiredHours, "Required-hours list is required."));
        this.unavailableSlots = Set.copyOf(Objects.requireNonNull(unavailableSlots, "Unavailable slots are required."));
        this.nonTeachingSlots = Set.copyOf(Objects.requireNonNull(nonTeachingSlots, "Non-teaching slots are required."));
        this.eligibility = Set.copyOf(Objects.requireNonNull(eligibility, "Eligibility pairs are required."));
        this.workingDays = workingDays;
        this.periodsPerDay = periodsPerDay;
        if (this.entries.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Timetable entries cannot contain null.");
        }
    }

    public int targetYear() { return targetYear; }
    public List<TimetableEntry> entries() { return entries; }
    public List<Faculty> faculty() { return faculty; }
    public List<RequiredHours> requiredHours() { return requiredHours; }
    public Set<FacultySlot> unavailableSlots() { return unavailableSlots; }
    public Set<NonTeachingSlot> nonTeachingSlots() { return nonTeachingSlots; }
    public Set<EligibilityPair> eligibility() { return eligibility; }
    public int workingDays() { return workingDays; }
    public int periodsPerDay() { return periodsPerDay; }
}
