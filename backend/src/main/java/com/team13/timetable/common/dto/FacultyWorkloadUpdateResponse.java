package com.team13.timetable.common.dto;

public record FacultyWorkloadUpdateResponse(long facultyId, int maximumWeeklyPeriods,
                                            int submittedYearsMarkedForRevalidation) { }
