package com.team13.timetable.common.dto;

public record FacultySubjectEligibilityDto(
        long facultyId,
        String facultyCode,
        String facultyName,
        String specialization,
        boolean facultyActive,
        long subjectId,
        String subjectCode,
        String subjectName,
        int yearNo,
        boolean subjectActive) { }
