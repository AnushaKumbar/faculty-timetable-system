package com.team13.timetable.common.dto;

public record MasterStatusDto(long termId, String status, int versionNo, Long validationRunId) { }
