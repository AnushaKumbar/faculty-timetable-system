package com.team13.timetable.e3.domain;

public record RequiredHours(int yearNo, long divisionId, long subjectId, int weeklyHours) {
    public RequiredHours {
        if (yearNo < 1 || yearNo > 4 || divisionId <= 0 || subjectId <= 0 || weeklyHours <= 0) {
            throw new IllegalArgumentException("Required weekly hours need valid year, division, subject and hours.");
        }
    }
}
