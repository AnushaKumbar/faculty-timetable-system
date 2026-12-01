package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Positive;

public record FacultySubjectEligibilityRequest(@Positive long facultyId, @Positive long subjectId) { }
