package com.team13.timetable.e3.domain;

public record FacultySlot(long facultyId, int dayNo, int periodNo) {
    public FacultySlot {
        if (facultyId <= 0 || dayNo <= 0 || periodNo <= 0) {
            throw new IllegalArgumentException("Faculty slot needs a valid faculty, day and period.");
        }
    }
}
