package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

/** One manual session, which may occupy several consecutive periods. */
public record TimetableAssignmentRequest(@Positive long divisionId, @Positive long subjectId,
                                         @Positive long facultyId, @Positive long roomId,
                                         @Min(1) @Max(7) int dayNo, @Positive int periodNo,
                                         @Min(0) @Max(255) int consecutivePeriods) { }
