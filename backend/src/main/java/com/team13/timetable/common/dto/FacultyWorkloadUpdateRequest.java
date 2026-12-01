package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

public record FacultyWorkloadUpdateRequest(@Positive @Max(65535) int maximumWeeklyPeriods) { }
