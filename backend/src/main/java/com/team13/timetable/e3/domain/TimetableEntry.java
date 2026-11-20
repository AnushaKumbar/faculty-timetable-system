package com.team13.timetable.e3.domain;

import java.util.Objects;

public final class TimetableEntry {
    private final long id;
    private final int yearNo;
    private final Section section;
    private final Subject subject;
    private final Faculty faculty;
    private final Room room;
    private final int dayNo;
    private final int periodNo;

    public TimetableEntry(long id, int yearNo, Section section, Subject subject, Faculty faculty,
                          Room room, int dayNo, int periodNo) {
        if (id < 0 || yearNo < 1 || yearNo > 4 || dayNo <= 0 || periodNo <= 0) {
            throw new IllegalArgumentException("Entry needs valid year, day, period and nonnegative id.");
        }
        this.id = id;
        this.yearNo = yearNo;
        this.section = Objects.requireNonNull(section, "Section is required.");
        this.subject = Objects.requireNonNull(subject, "Subject is required.");
        this.faculty = Objects.requireNonNull(faculty, "Faculty is required.");
        this.room = Objects.requireNonNull(room, "Room is required.");
        if (yearNo != section.yearNo() || yearNo != subject.yearNo()) {
            throw new IllegalArgumentException("Entry, section and subject must belong to the same academic year.");
        }
        this.dayNo = dayNo;
        this.periodNo = periodNo;
    }

    public long id() { return id; }
    public int yearNo() { return yearNo; }
    public Section section() { return section; }
    public Subject subject() { return subject; }
    public Faculty faculty() { return faculty; }
    public Room room() { return room; }
    public int dayNo() { return dayNo; }
    public int periodNo() { return periodNo; }
}
