package com.team13.timetable.common.dto;

import java.util.List;

public record FacultyTimetableDto(long termId, String termCode, String academicYear, int semesterNo,
                                  String facultyCode, String facultyName, int assignedWeeklyHours,
                                  int maximumWeeklyHours, List<TimetableEntryDto> entries) {
    public FacultyTimetableDto { entries = List.copyOf(entries); }
}
