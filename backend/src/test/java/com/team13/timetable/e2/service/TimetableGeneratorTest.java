package com.team13.timetable.e2.service;

import com.team13.timetable.common.dto.ConstraintSnapshot;
import com.team13.timetable.common.dto.GenerationResult;
import com.team13.timetable.common.dto.RoomTypeDto;
import com.team13.timetable.common.dto.SubjectTypeDto;
import com.team13.timetable.common.dto.TimetableEntryDto;
import com.team13.timetable.e3.domain.EligibilityPair;
import com.team13.timetable.e3.domain.Faculty;
import com.team13.timetable.e3.domain.FacultySlot;
import com.team13.timetable.e3.domain.NonTeachingSlot;
import com.team13.timetable.e3.domain.RequiredHours;
import com.team13.timetable.e3.domain.Room;
import com.team13.timetable.e3.domain.RoomKind;
import com.team13.timetable.e3.domain.Section;
import com.team13.timetable.e3.domain.Subject;
import com.team13.timetable.e3.domain.SubjectKind;
import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.TimetableEntry;
import com.team13.timetable.e3.service.ValidationEngine;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimetableGeneratorTest {

    private final TimetableGenerator generator = new TimetableGenerator();

    @Test
    void smallHandVerifiableProblemProducesExactHoursAndE3CleanSchedule() {
        ConstraintSnapshot snapshot = smallExample(1, 30, 10.0);

        GenerationResult result = generator.generate(snapshot);

        assertEquals(GenerationResult.Outcome.FEASIBLE, result.outcome(), result.blockingConstraints().toString());
        assertEquals(5, result.entries().size());
        assertEquals(2, result.entries().stream().filter(entry -> entry.subjectId() == 201).count());
        assertEquals(3, result.entries().stream().filter(entry -> entry.subjectId() == 202).count());
        assertEquals(1, result.relaxationTier());
        assertTrue(result.relaxations().isEmpty());
        assertEquals(71, result.allocationVersionId());
        assertEquals("allocation-fingerprint", result.allocationFingerprint());
        assertTrue(new ValidationEngine().validateYear(toE3Timetable(snapshot, result.entries())).isValid());
    }

    @Test
    void earlierYearFacultyAndRoomSlotsAreRemovedBeforeSearch() {
        ConstraintSnapshot base = smallExample(2, 30, 10.0);
        TimetableEntryDto fixed = entry(1, 1, 101, "Y1A", 20, 201, "Y1S1", SubjectTypeDto.THEORY,
                301, "F01", 6, 401, "R1", RoomTypeDto.CLASSROOM, 30, 1, 1);
        ConstraintSnapshot snapshot = copy(base, 2, List.of(fixed), List.of(new ConstraintSnapshot.SourceYearInput(1, 81, "year-one-hash")));

        GenerationResult result = generator.generate(snapshot);

        assertEquals(GenerationResult.Outcome.FEASIBLE, result.outcome(), result.blockingConstraints().toString());
        assertTrue(result.entries().stream().noneMatch(entry -> entry.facultyId() == 301
                && entry.dayNo() == 1 && entry.periodNo() == 1));
        assertTrue(result.entries().stream().noneMatch(entry -> entry.roomId() == 401
                && entry.dayNo() == 1 && entry.periodNo() == 1));
        assertEquals(81, result.sourceYears().getFirst().versionId());
    }

    @Test
    void prechecksReportMissingEligibilityAndInsufficientCapacityWithoutSearching() {
        ConstraintSnapshot base = smallExample(1, 30, 10.0);
        ConstraintSnapshot noTeachers = copyWithEligibility(base, Set.of());
        GenerationResult noEligibleResult = generator.generate(noTeachers);
        assertEquals(GenerationResult.Outcome.UNSATISFIABLE, noEligibleResult.outcome());
        assertTrue(noEligibleResult.blockingConstraints().stream().anyMatch(message -> message.contains("No active faculty")));
        assertEquals(0, noEligibleResult.nodesExplored());

        ConstraintSnapshot labOnlyClassroom = new ConstraintSnapshot(1, 1, 1, 2, 3, 30, 10.0,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 6)),
                List.of(subject(202, "LAB", SubjectTypeDto.LAB)), List.of(division(101, 1, "A", 20)),
                List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(101, 202, 3)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 202)), Set.of(), Set.of(), List.of(), List.of());
        GenerationResult noLabResult = generator.generate(labOnlyClassroom);
        assertEquals(GenerationResult.Outcome.UNSATISFIABLE, noLabResult.outcome());
        assertTrue(noLabResult.blockingConstraints().stream().anyMatch(message -> message.contains("No room")));
    }

    @Test
    void honorsConfiguredRequiredRoomTypeForTheorySubjects() {
        ConstraintSnapshot base=smallExample(1,30,10.0);
        List<ConstraintSnapshot.SubjectInput> configured=base.subjects().stream().map(subject->subject.id()==201
                ?new ConstraintSnapshot.SubjectInput(subject.id(),subject.code(),subject.yearNo(),subject.type(),RoomTypeDto.LAB):subject).toList();
        List<ConstraintSnapshot.RoomInput> classrooms=base.rooms().stream().map(room->new ConstraintSnapshot.RoomInput(room.id(),room.code(),RoomTypeDto.CLASSROOM,room.capacity())).toList();
        ConstraintSnapshot snapshot=new ConstraintSnapshot(base.termId(),base.departmentId(),base.targetYear(),base.workingDays(),base.periodsPerDay(),base.generationTimeoutSeconds(),base.workloadVarianceTarget(),base.allocationVersionId(),base.allocationFingerprint(),base.faculty(),configured,base.divisions(),classrooms,base.allocations(),base.eligibility(),base.facultyAvailability(),base.nonTeachingSlots(),base.earlierYearEntries(),base.sourceYears());
        GenerationResult result=generator.generate(snapshot);
        assertEquals(GenerationResult.Outcome.UNSATISFIABLE,result.outcome());
        assertTrue(result.blockingConstraints().stream().anyMatch(message->message.contains("No room")));
    }

    @Test
    void generatesConfiguredConsecutiveSubjectBlocks() {
        ConstraintSnapshot base=smallExample(1,30,10.0);
        List<ConstraintSnapshot.SubjectInput> configured=base.subjects().stream().map(subject->subject.id()==202
                ?new ConstraintSnapshot.SubjectInput(subject.id(),subject.code(),subject.yearNo(),subject.type(),subject.requiredRoomType(),2):subject).toList();
        List<ConstraintSnapshot.AllocationInput> allocations=base.allocations().stream().map(allocation->allocation.subjectId()==202
                ?new ConstraintSnapshot.AllocationInput(allocation.divisionId(),allocation.subjectId(),2):allocation).toList();
        ConstraintSnapshot snapshot=new ConstraintSnapshot(base.termId(),base.departmentId(),base.targetYear(),base.workingDays(),base.periodsPerDay(),base.generationTimeoutSeconds(),base.workloadVarianceTarget(),base.allocationVersionId(),base.allocationFingerprint(),base.faculty(),configured,base.divisions(),base.rooms(),allocations,base.eligibility(),base.facultyAvailability(),base.nonTeachingSlots(),base.earlierYearEntries(),base.sourceYears());
        GenerationResult result=generator.generate(snapshot);
        assertEquals(GenerationResult.Outcome.FEASIBLE,result.outcome());
        List<TimetableEntryDto> block=result.entries().stream().filter(entry->entry.subjectId()==202).toList();
        assertEquals(2,block.size());
        assertEquals(block.get(0).dayNo(),block.get(1).dayNo());
        assertEquals(1,Math.abs(block.get(0).periodNo()-block.get(1).periodNo()));
        assertEquals(2,block.getFirst().requiredConsecutivePeriods());
    }

    @Test
    void facultyPreferencesRelaxBeforeWorkloadBalanceAndScoreUsesApprovedFormula() {
        ConstraintSnapshot preferenceConflict = new ConstraintSnapshot(9, 1, 1, 1, 1, 15, 0.0,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 2), faculty(302, "F02", 2)),
                List.of(subject(201, "S1", SubjectTypeDto.THEORY), subject(202, "S2", SubjectTypeDto.THEORY)),
                List.of(division(101, 1, "A", 20), division(102, 1, "B", 20)),
                List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30), room(402, "R2", RoomTypeDto.CLASSROOM, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(101, 201, 1),
                        new ConstraintSnapshot.AllocationInput(102, 202, 1)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201), new ConstraintSnapshot.EligibilityInput(302, 201),
                        new ConstraintSnapshot.EligibilityInput(301, 202), new ConstraintSnapshot.EligibilityInput(302, 202)),
                Set.of(new ConstraintSnapshot.FacultyAvailabilityInput(301, 1, 1, true)), Set.of(), List.of(), List.of());
        GenerationResult preferenceRelaxed = generator.generate(preferenceConflict);
        assertEquals(GenerationResult.Outcome.FEASIBLE, preferenceRelaxed.outcome());
        assertEquals(2, preferenceRelaxed.relaxationTier());
        assertEquals(List.of("Faculty preferences"), preferenceRelaxed.relaxations());
        assertEquals(0.0, preferenceRelaxed.workloadVariance());

        ConstraintSnapshot scoreProblem = new ConstraintSnapshot(10, 1, 1, 1, 1, 15, null,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 2), faculty(302, "F02", 2)),
                List.of(subject(201, "S1", SubjectTypeDto.THEORY)), List.of(division(101, 1, "A", 20)),
                List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30), room(402, "R2", RoomTypeDto.CLASSROOM, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(101, 201, 1)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201), new ConstraintSnapshot.EligibilityInput(302, 201)),
                Set.of(new ConstraintSnapshot.FacultyAvailabilityInput(301, 1, 1, true)), Set.of(), List.of(), List.of());
        GenerationResult scored = generator.generate(scoreProblem);
        assertEquals(1, scored.relaxationTier());
        assertEquals(1, scored.preferenceMatches());
        assertEquals(0.25, scored.workloadVariance(), 0.00001);
        assertEquals(1.75, scored.score(), 0.00001);
    }

    @Test
    void workloadBalanceTargetRelaxesOnlyAfterFacultyPreferences() {
        ConstraintSnapshot snapshot = new ConstraintSnapshot(11, 1, 1, 1, 1, 15, 0.0,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 2), faculty(302, "F02", 2)),
                List.of(subject(201, "S1", SubjectTypeDto.THEORY)), List.of(division(101, 1, "A", 20)),
                List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(101, 201, 1)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201)),
                Set.of(new ConstraintSnapshot.FacultyAvailabilityInput(301, 1, 1, true)), Set.of(), List.of(), List.of());

        GenerationResult result = generator.generate(snapshot);

        assertEquals(GenerationResult.Outcome.FEASIBLE, result.outcome(), result.blockingConstraints().toString());
        assertEquals(3, result.relaxationTier());
        assertEquals(List.of("Faculty preferences", "Workload-balance target"), result.relaxations());
    }

    @Test
    void reportsUnsatisfiableEarlierYearOccupancyAndRejectsNullSnapshot() {
        ConstraintSnapshot base = new ConstraintSnapshot(12, 1, 2, 1, 1, 15, null,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 4)),
                List.of(new ConstraintSnapshot.SubjectInput(201, "Y2S1", 2, SubjectTypeDto.THEORY)),
                List.of(division(102, 2, "B", 20)), List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(102, 201, 1)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201)), Set.of(), Set.of(),
                List.of(entry(1, 1, 101, "Y1A", 20, 202, "Y1S1", SubjectTypeDto.THEORY,
                        301, "F01", 4, 401, "R1", RoomTypeDto.CLASSROOM, 30, 1, 1)),
                List.of(new ConstraintSnapshot.SourceYearInput(1, 81, "year-one-hash")));

        GenerationResult result = generator.generate(base);
        assertEquals(GenerationResult.Outcome.UNSATISFIABLE, result.outcome());
        assertTrue(result.blockingConstraints().stream().anyMatch(message -> message.contains("earlier-year restrictions")));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(null));
    }

    @Test
    void timesOutOnLargeUnsatisfiableSearchWithoutReturningPartialEntries() {
        List<ConstraintSnapshot.DivisionInput> divisions = List.of(division(101, 1, "A", 10), division(102, 1, "B", 10));
        List<ConstraintSnapshot.SubjectInput> subjects = List.of(subject(201, "S1", SubjectTypeDto.THEORY),
                subject(202, "S2", SubjectTypeDto.THEORY));
        List<ConstraintSnapshot.AllocationInput> allocations = List.of(
                new ConstraintSnapshot.AllocationInput(101, 201, 21),
                new ConstraintSnapshot.AllocationInput(102, 202, 21));
        List<ConstraintSnapshot.RoomInput> rooms = List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 20),
                room(402, "R2", RoomTypeDto.CLASSROOM, 20));
        ConstraintSnapshot snapshot = new ConstraintSnapshot(13, 1, 1, 5, 7, 1, null,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 50)), subjects, divisions, rooms, allocations,
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201), new ConstraintSnapshot.EligibilityInput(301, 202)),
                Set.of(), Set.of(), List.of(), List.of());

        GenerationResult result = generator.generate(snapshot);

        assertEquals(GenerationResult.Outcome.TIMED_OUT, result.outcome());
        assertTrue(result.entries().isEmpty(), "A timeout must never return a partial timetable to be saved.");
        assertTrue(result.elapsedMillis() <= 1500, "The local timer should stay close to its one-second budget.");
    }

    private static ConstraintSnapshot smallExample(int targetYear, int timeoutSeconds, Double varianceTarget) {
        List<ConstraintSnapshot.SourceYearInput> sources = targetYear == 1 ? List.of()
                : List.of(new ConstraintSnapshot.SourceYearInput(1, 81, "year-one-hash"));
        int subjectYear = targetYear;
        int divisionId = targetYear == 1 ? 101 : 102;
        return new ConstraintSnapshot(8, 1, targetYear, 2, 3, timeoutSeconds, varianceTarget,
                71, "allocation-fingerprint", List.of(faculty(301, "F01", 6), faculty(302, "F02", 6)),
                List.of(new ConstraintSnapshot.SubjectInput(201, "S" + subjectYear + "1", subjectYear, SubjectTypeDto.THEORY),
                        new ConstraintSnapshot.SubjectInput(202, "S" + subjectYear + "2", subjectYear, SubjectTypeDto.LAB)),
                List.of(division(divisionId, targetYear, "A", 20)),
                List.of(room(401, "R1", RoomTypeDto.CLASSROOM, 30), room(402, "L1", RoomTypeDto.LAB, 30)),
                List.of(new ConstraintSnapshot.AllocationInput(divisionId, 201, 2),
                        new ConstraintSnapshot.AllocationInput(divisionId, 202, 3)),
                Set.of(new ConstraintSnapshot.EligibilityInput(301, 201), new ConstraintSnapshot.EligibilityInput(302, 201),
                        new ConstraintSnapshot.EligibilityInput(302, 202)),
                Set.of(new ConstraintSnapshot.FacultyAvailabilityInput(301, 1, 1, true),
                        new ConstraintSnapshot.FacultyAvailabilityInput(301, 1, 3, true),
                        new ConstraintSnapshot.FacultyAvailabilityInput(302, 2, 1, true),
                        new ConstraintSnapshot.FacultyAvailabilityInput(302, 2, 2, true),
                        new ConstraintSnapshot.FacultyAvailabilityInput(302, 2, 3, true)),
                Set.of(), List.of(), sources);
    }

    private static ConstraintSnapshot copy(ConstraintSnapshot base, int year,
                                           List<TimetableEntryDto> fixed,
                                           List<ConstraintSnapshot.SourceYearInput> sources) {
        int divisionId = 102;
        return new ConstraintSnapshot(base.termId(), base.departmentId(), year, base.workingDays(), base.periodsPerDay(),
                base.generationTimeoutSeconds(), base.workloadVarianceTarget(), base.allocationVersionId(),
                base.allocationFingerprint(), base.faculty(),
                List.of(new ConstraintSnapshot.SubjectInput(201, "S21", year, SubjectTypeDto.THEORY),
                        new ConstraintSnapshot.SubjectInput(202, "S22", year, SubjectTypeDto.LAB)),
                List.of(division(divisionId, year, "B", 20)), base.rooms(),
                List.of(new ConstraintSnapshot.AllocationInput(divisionId, 201, 2),
                        new ConstraintSnapshot.AllocationInput(divisionId, 202, 3)),
                base.eligibility(), base.facultyAvailability(), base.nonTeachingSlots(), fixed, sources);
    }

    private static ConstraintSnapshot copyWithEligibility(ConstraintSnapshot base,
                                                          Set<ConstraintSnapshot.EligibilityInput> eligibility) {
        return new ConstraintSnapshot(base.termId(), base.departmentId(), base.targetYear(), base.workingDays(),
                base.periodsPerDay(), base.generationTimeoutSeconds(), base.workloadVarianceTarget(),
                base.allocationVersionId(), base.allocationFingerprint(), base.faculty(), base.subjects(),
                base.divisions(), base.rooms(), base.allocations(), eligibility, base.facultyAvailability(),
                base.nonTeachingSlots(), base.earlierYearEntries(), base.sourceYears());
    }

    private static Timetable toE3Timetable(ConstraintSnapshot snapshot, List<TimetableEntryDto> entries) {
        Map<Long, Faculty> faculty = new HashMap<>();
        snapshot.faculty().forEach(input -> faculty.put(input.id(), new Faculty(input.id(), input.code(), input.maxWeeklyHours())));
        Map<Long, Subject> subjects = new HashMap<>();
        snapshot.subjects().forEach(input -> subjects.put(input.id(), new Subject(input.id(), input.code(), input.yearNo(),
                input.type() == SubjectTypeDto.LAB ? SubjectKind.LAB : SubjectKind.THEORY,
                input.requiredRoomType() == RoomTypeDto.LAB ? RoomKind.LAB : RoomKind.CLASSROOM,
                input.requiredConsecutivePeriods())));
        Map<Long, Section> sections = new HashMap<>();
        snapshot.divisions().forEach(input -> sections.put(input.id(), new Section(input.id(), input.yearNo(), input.code(), input.strength())));
        Map<Long, Room> rooms = new HashMap<>();
        snapshot.rooms().forEach(input -> rooms.put(input.id(), new Room(input.id(), input.code(),
                input.type() == RoomTypeDto.LAB ? RoomKind.LAB : RoomKind.CLASSROOM, input.capacity())));
        List<TimetableEntry> domainEntries = entries.stream().map(input -> new TimetableEntry(input.id(), input.yearNo(),
                sections.get(input.divisionId()), subjects.get(input.subjectId()), faculty.get(input.facultyId()),
                rooms.get(input.roomId()), input.dayNo(), input.periodNo())).toList();
        List<RequiredHours> required = snapshot.allocations().stream().map(input -> new RequiredHours(snapshot.targetYear(),
                input.divisionId(), input.subjectId(), input.weeklyHours())).toList();
        Set<EligibilityPair> eligibility = snapshot.eligibility().stream()
                .map(input -> new EligibilityPair(input.facultyId(), input.subjectId())).collect(java.util.stream.Collectors.toSet());
        Set<FacultySlot> unavailable = snapshot.facultyAvailability().stream().filter(input -> !input.preferred())
                .map(input -> new FacultySlot(input.facultyId(), input.dayNo(), input.periodNo()))
                .collect(java.util.stream.Collectors.toSet());
        Set<NonTeachingSlot> nonTeaching = snapshot.nonTeachingSlots().stream()
                .map(input -> new NonTeachingSlot(input.dayNo(), input.periodNo())).collect(java.util.stream.Collectors.toSet());
        return new Timetable(snapshot.targetYear(), domainEntries, List.copyOf(faculty.values()), required,
                unavailable, nonTeaching, eligibility, snapshot.workingDays(), snapshot.periodsPerDay());
    }

    private static ConstraintSnapshot.FacultyInput faculty(long id, String code, int maxHours) {
        return new ConstraintSnapshot.FacultyInput(id, code, maxHours, true);
    }
    private static ConstraintSnapshot.SubjectInput subject(long id, String code, SubjectTypeDto type) {
        return new ConstraintSnapshot.SubjectInput(id, code, 1, type);
    }
    private static ConstraintSnapshot.DivisionInput division(long id, int year, String code, int strength) {
        return new ConstraintSnapshot.DivisionInput(id, year, code, strength);
    }
    private static ConstraintSnapshot.RoomInput room(long id, String code, RoomTypeDto type, int capacity) {
        return new ConstraintSnapshot.RoomInput(id, code, type, capacity);
    }
    private static TimetableEntryDto entry(long id, int year, long divisionId, String divisionCode, int strength,
                                           long subjectId, String subjectCode, SubjectTypeDto subjectType,
                                           long facultyId, String facultyCode, int maxHours,
                                           long roomId, String roomCode, RoomTypeDto roomType, int capacity,
                                           int day, int period) {
        return new TimetableEntryDto(id, year, divisionId, divisionCode, strength, subjectId, subjectCode,
                subjectType, facultyId, facultyCode, maxHours, roomId, roomCode, roomType, capacity, day, period);
    }
}
