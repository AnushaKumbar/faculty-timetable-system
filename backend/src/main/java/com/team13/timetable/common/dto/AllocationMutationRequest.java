package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Positive;

public record AllocationMutationRequest(@Positive long divisionId, @Positive long subjectId,
                                       @Positive int weeklyHours) {
}
