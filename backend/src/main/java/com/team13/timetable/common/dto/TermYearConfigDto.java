package com.team13.timetable.common.dto;

import java.util.List;

public record TermYearConfigDto(int yearNo, int workingDaysPerWeek, int periodsPerDay,
                                List<PeriodTimeDto> periodTimes, List<BreakPeriodDto> breaks) {
    public record PeriodTimeDto(int periodNo, String startTime, String endTime) { }
    public record BreakPeriodDto(int dayNo, int periodNo, String label) { }
}
