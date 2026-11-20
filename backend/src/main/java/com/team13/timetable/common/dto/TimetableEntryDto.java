package com.team13.timetable.common.dto;

import java.util.Objects;

/** Plain value transfer object shared by persistence, generation and validation. */
public record TimetableEntryDto(long id, int yearNo, long divisionId, String divisionCode, int divisionStrength,
                                long subjectId, String subjectCode, SubjectTypeDto subjectType,
                                long facultyId, String facultyCode, int facultyMaxWeeklyHours,
                                long roomId, String roomCode, RoomTypeDto roomType, int roomCapacity,
                                int dayNo, int periodNo) {
    public TimetableEntryDto {
        if (id < 0 || yearNo < 1 || yearNo > 4 || divisionId <= 0 || divisionStrength <= 0
                || subjectId <= 0 || facultyId <= 0 || facultyMaxWeeklyHours <= 0
                || roomId <= 0 || roomCapacity <= 0 || dayNo <= 0 || periodNo <= 0) {
            throw new IllegalArgumentException("Timetable entry has an invalid identifier, year, resource or slot.");
        }
        if (divisionCode == null || divisionCode.isBlank() || subjectCode == null || subjectCode.isBlank()
                || facultyCode == null || facultyCode.isBlank() || roomCode == null || roomCode.isBlank()) {
            throw new IllegalArgumentException("Timetable entry resource codes are required.");
        }
        Objects.requireNonNull(subjectType, "Subject type is required.");
        Objects.requireNonNull(roomType, "Room type is required.");
    }
}
