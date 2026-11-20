package com.team13.timetable.e3.domain;

public final class Faculty {
    private final long id;
    private final String code;
    private final int maxWeeklyHours;

    public Faculty(long id, String code, int maxWeeklyHours) {
        if (id <= 0 || code == null || code.isBlank() || maxWeeklyHours <= 0) {
            throw new IllegalArgumentException("Faculty needs a positive id, code and weekly maximum.");
        }
        this.id = id;
        this.code = code;
        this.maxWeeklyHours = maxWeeklyHours;
    }

    public long id() { return id; }
    public String code() { return code; }
    public int maxWeeklyHours() { return maxWeeklyHours; }
}
