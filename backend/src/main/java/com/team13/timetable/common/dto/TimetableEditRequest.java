package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Positive;

public record TimetableEditRequest(@Positive long divisionId, @Positive long subjectId,
                                   @Positive long facultyId, @Positive long roomId,
                                   @Positive int dayNo, @Positive int periodNo) { }
