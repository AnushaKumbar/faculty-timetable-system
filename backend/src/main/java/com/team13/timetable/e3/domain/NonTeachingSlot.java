package com.team13.timetable.e3.domain;

public record NonTeachingSlot(int dayNo, int periodNo) {
    public NonTeachingSlot {
        if (dayNo <= 0 || periodNo <= 0) {
            throw new IllegalArgumentException("Non-teaching slot needs a positive day and period.");
        }
    }
}
