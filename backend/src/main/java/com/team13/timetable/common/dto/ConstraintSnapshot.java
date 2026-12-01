package com.team13.timetable.common.dto;

import java.util.List;
import java.util.Set;

/** Frozen E1 inputs for one generation run. The E2 solver never reads the database. */
public record ConstraintSnapshot(
        long termId,
        long departmentId,
        int targetYear,
        int workingDays,
        int periodsPerDay,
        int generationTimeoutSeconds,
        Double workloadVarianceTarget,
        long allocationVersionId,
        String allocationFingerprint,
        List<FacultyInput> faculty,
        List<SubjectInput> subjects,
        List<DivisionInput> divisions,
        List<RoomInput> rooms,
        List<AllocationInput> allocations,
        Set<EligibilityInput> eligibility,
        Set<FacultyAvailabilityInput> facultyAvailability,
        Set<SlotInput> nonTeachingSlots,
        List<TimetableEntryDto> earlierYearEntries,
        List<SourceYearInput> sourceYears) {

    public ConstraintSnapshot {
        if (termId <= 0 || departmentId <= 0 || targetYear < 1 || targetYear > 4
                || workingDays < 1 || workingDays > 7 || periodsPerDay < 1
                || generationTimeoutSeconds < 1 || generationTimeoutSeconds > 300
                || allocationVersionId <= 0 || allocationFingerprint == null || allocationFingerprint.isBlank()) {
            throw new IllegalArgumentException("Generation snapshot metadata or time limits are invalid.");
        }
        faculty = List.copyOf(faculty);
        subjects = List.copyOf(subjects);
        divisions = List.copyOf(divisions);
        rooms = List.copyOf(rooms);
        allocations = List.copyOf(allocations);
        eligibility = Set.copyOf(eligibility);
        facultyAvailability = Set.copyOf(facultyAvailability);
        nonTeachingSlots = Set.copyOf(nonTeachingSlots);
        earlierYearEntries = List.copyOf(earlierYearEntries);
        sourceYears = List.copyOf(sourceYears);
        if (workloadVarianceTarget != null && workloadVarianceTarget < 0) {
            throw new IllegalArgumentException("Workload variance target cannot be negative.");
        }
        if (faculty.stream().anyMatch(input -> input == null)
                || subjects.stream().anyMatch(input -> input == null)
                || divisions.stream().anyMatch(input -> input == null)
                || rooms.stream().anyMatch(input -> input == null)
                || allocations.stream().anyMatch(input -> input == null)
                || earlierYearEntries.stream().anyMatch(input -> input == null)
                || sourceYears.stream().anyMatch(input -> input == null)) {
            throw new IllegalArgumentException("Generation snapshot collections cannot contain null.");
        }
    }

    public record FacultyInput(long id, String code, int maxWeeklyHours, boolean active) {
        public FacultyInput {
            if (id <= 0 || code == null || code.isBlank() || maxWeeklyHours <= 0) {
                throw new IllegalArgumentException("Faculty input is invalid.");
            }
        }
    }

    public record SubjectInput(long id, String code, int yearNo, SubjectTypeDto type, RoomTypeDto requiredRoomType,int requiredConsecutivePeriods) {
        public SubjectInput(long id,String code,int yearNo,SubjectTypeDto type) {
            this(id,code,yearNo,type,type==SubjectTypeDto.LAB?RoomTypeDto.LAB:RoomTypeDto.CLASSROOM,type==SubjectTypeDto.LAB?3:1);
        }
        public SubjectInput(long id,String code,int yearNo,SubjectTypeDto type,RoomTypeDto requiredRoomType) {
            this(id,code,yearNo,type,requiredRoomType,type==SubjectTypeDto.LAB?3:1);
        }
        public SubjectInput {
            if (id <= 0 || code == null || code.isBlank() || yearNo < 1 || yearNo > 4 || type == null || requiredRoomType == null
                    || (type == SubjectTypeDto.LAB ? requiredConsecutivePeriods < 2 || requiredConsecutivePeriods > 3 : requiredConsecutivePeriods != 1)) {
                throw new IllegalArgumentException("Subject input is invalid.");
            }
        }
    }

    public record DivisionInput(long id, int yearNo, String code, int strength) {
        public DivisionInput {
            if (id <= 0 || yearNo < 1 || yearNo > 4 || code == null || code.isBlank() || strength <= 0) {
                throw new IllegalArgumentException("Division input is invalid.");
            }
        }
    }

    public record RoomInput(long id, String code, RoomTypeDto type, int capacity) {
        public RoomInput {
            if (id <= 0 || code == null || code.isBlank() || type == null || capacity <= 0) {
                throw new IllegalArgumentException("Room input is invalid.");
            }
        }
    }

    public record AllocationInput(long divisionId, long subjectId, int weeklyHours) {
        public AllocationInput {
            if (divisionId <= 0 || subjectId <= 0 || weeklyHours <= 0) {
                throw new IllegalArgumentException("Academic allocation input is invalid.");
            }
        }
    }

    public record EligibilityInput(long facultyId, long subjectId) {
        public EligibilityInput {
            if (facultyId <= 0 || subjectId <= 0) throw new IllegalArgumentException("Eligibility input is invalid.");
        }
    }

    public record FacultyAvailabilityInput(long facultyId, int dayNo, int periodNo, boolean preferred) {
        public FacultyAvailabilityInput {
            if (facultyId <= 0 || dayNo <= 0 || periodNo <= 0) {
                throw new IllegalArgumentException("Faculty availability input is invalid.");
            }
        }
    }

    public record SlotInput(int dayNo, int periodNo) {
        public SlotInput {
            if (dayNo <= 0 || periodNo <= 0) throw new IllegalArgumentException("Slot input is invalid.");
        }
    }

    public record SourceYearInput(int yearNo, long versionId, String fingerprint) {
        public SourceYearInput {
            if (yearNo < 1 || yearNo > 3 || versionId <= 0 || fingerprint == null || fingerprint.isBlank()) {
                throw new IllegalArgumentException("Earlier-year source version is invalid.");
            }
        }
    }
}
