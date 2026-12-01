package com.team13.timetable.e3.service;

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
import com.team13.timetable.e3.domain.ValidationReport;
import com.team13.timetable.e3.domain.Violation;
import com.team13.timetable.e3.domain.ViolationSeverity;
import com.team13.timetable.e3.exception.PublishBlockedException;
import com.team13.timetable.e3.rules.FacultyClashRule;
import com.team13.timetable.e3.rules.ValidationRule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationEngineTest {

    @Test
    void acceptsKnownCleanAndEmptyTimetables() {
        ValidationEngine engine = new ValidationEngine();
        assertTrue(engine.validateYear(cleanTimetable()).isValid());
        assertTrue(engine.validateYear(timetable(List.of(), List.of(), List.of(), Set.of(), Set.of(), Set.of())).isValid());
    }

    @Test
    void detectsFacultyRoomAndDivisionClashesUsingSharedClashRule() {
        Faculty facultyTwo = faculty(2, "F02", 10);
        TimetableEntry base = entry(1, 1, section(1, 1, "A", 24), subject(1, 1, "S1", SubjectKind.THEORY),
                faculty(1, "F01", 10), room(1, RoomKind.CLASSROOM, 30), 1, 1);
        TimetableEntry sameFaculty = entry(2, 1, section(2, 1, "B", 24), subject(2, 1, "S2", SubjectKind.THEORY),
                base.faculty(), room(2, RoomKind.CLASSROOM, 30), 1, 1);
        TimetableEntry sameRoom = entry(3, 1, section(3, 1, "C", 24), subject(3, 1, "S3", SubjectKind.THEORY),
                facultyTwo, base.room(), 1, 1);
        TimetableEntry sameSection = entry(4, 1, base.section(), subject(4, 1, "S4", SubjectKind.THEORY),
                faculty(3, "F03", 10), room(3, RoomKind.CLASSROOM, 30), 1, 1);
        List<RequiredHours> requirements = List.of(
                required(1, 1, 1), required(1, 2, 2), required(1, 3, 3), required(1, 1, 4));

        ValidationReport report = new ValidationEngine().validateYear(timetable(
                List.of(base, sameFaculty, sameRoom, sameSection),
                List.of(base.faculty(), facultyTwo, faculty(3, "F03", 10)), requirements,
                Set.of(eligible(base.faculty(), base.subject()), eligible(base.faculty(), sameFaculty.subject()),
                        eligible(facultyTwo, sameRoom.subject()), eligible(faculty(3, "F03", 10), sameSection.subject())),
                Set.of(), Set.of()));

        assertEquals(Set.of("FacultyClashRule", "RoomClashRule", "SectionClashRule"),
                report.violations().stream().map(Violation::rule).collect(java.util.stream.Collectors.toSet()));
        assertEquals(3, report.violations().size());
    }

    @Test
    void reportsExactlyOneCrossYearFacultyClashWithBothYears() {
        Faculty sharedFaculty = faculty(1, "F01", 20);
        TimetableEntry yearOne = entry(1, 1, section(1, 1, "A", 20), subject(1, 1, "Y1S1", SubjectKind.THEORY),
                sharedFaculty, room(1, RoomKind.CLASSROOM, 30), 1, 2);
        TimetableEntry yearTwo = entry(2, 2, section(2, 2, "A", 20), subject(2, 2, "Y2S1", SubjectKind.THEORY),
                sharedFaculty, room(2, RoomKind.CLASSROOM, 30), 1, 2);
        Timetable timetable = timetable(List.of(yearOne, yearTwo), List.of(sharedFaculty),
                List.of(required(1, 1, 1), required(2, 2, 2)),
                Set.of(eligible(sharedFaculty, yearOne.subject()), eligible(sharedFaculty, yearTwo.subject())),
                Set.of(), Set.of());

        ValidationReport report = new ValidationEngine().validateCombined(timetable);

        assertEquals(1, report.violations().size());
        Violation clash = report.violations().getFirst();
        assertEquals("FacultyClashRule", clash.rule());
        assertTrue(Set.of(clash.yearNo(), clash.otherYearNo()).containsAll(Set.of(1, 2)));
        assertEquals(1, clash.dayNo());
        assertEquals(2, clash.periodNo());
    }

    @Test
    void validatesWorkloadAtMaximumAndFindsWorkloadOverMaximum() {
        TimetableEntry entry = entry(1, 1, section(1, 1, "A", 24), subject(1, 1, "S1", SubjectKind.THEORY),
                faculty(1, "F01", 1), room(1, RoomKind.CLASSROOM, 30), 1, 1);
        assertTrue(new ValidationEngine().validateYear(timetable(List.of(entry), List.of(entry.faculty()),
                List.of(required(1, 1, 1)), Set.of(eligible(entry.faculty(), entry.subject())), Set.of(), Set.of())).isValid());

        TimetableEntry second = entry(2, 1, section(2, 1, "B", 24), subject(2, 1, "S2", SubjectKind.THEORY),
                entry.faculty(), room(2, RoomKind.CLASSROOM, 30), 1, 2);
        ValidationReport report = new ValidationEngine().validateYear(timetable(List.of(entry, second),
                List.of(entry.faculty()), List.of(required(1, 1, 1), required(1, 2, 2)),
                Set.of(eligible(entry.faculty(), entry.subject()), eligible(entry.faculty(), second.subject())), Set.of(), Set.of()));
        assertTrue(report.violations().stream().anyMatch(v -> v.rule().equals("WorkloadRule")));
    }

    @Test
    void validatesAvailabilityEligibilityLabCapacityHoursAndCalendarRules() {
        TimetableEntry entry = entry(1, 1, section(1, 1, "A", 40), subject(1, 1, "LAB1", SubjectKind.LAB),
                faculty(1, "F01", 20), room(1, RoomKind.CLASSROOM, 20), 6, 8);
        Timetable bad = timetable(List.of(entry), List.of(entry.faculty()), List.of(required(1, 1, 1)), Set.of(),
                Set.of(new FacultySlot(1, 6, 8)), Set.of(new NonTeachingSlot(6, 8)));

        ValidationReport report = new ValidationEngine().validateYear(bad);
        Set<String> failedRules = report.violations().stream().map(Violation::rule)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(failedRules.containsAll(Set.of("LabRoomRule", "RoomCapacityRule", "AvailabilityRule",
                "FacultyEligibilityRule", "NonTeachingPeriodRule", "CalendarBoundsRule")));

        Timetable shortHours = timetable(List.of(), List.of(), List.of(required(1, 1, 1)), Set.of(), Set.of(), Set.of());
        assertTrue(new ValidationEngine().validateYear(shortHours).violations().stream()
                .anyMatch(v -> v.rule().equals("RequiredHoursRule")));
    }

    @Test
    void enforcesConfiguredRoomTypeForNonLabSubject() {
        Faculty teacher=faculty(1,"F01",20);
        Subject subject=new Subject(1,"T1",1,SubjectKind.THEORY,RoomKind.LAB);
        TimetableEntry entry=entry(1,1,section(1,1,"A",20),subject,teacher,room(1,RoomKind.CLASSROOM,30),1,1);
        ValidationReport report=new ValidationEngine().validateYear(timetable(List.of(entry),List.of(teacher),
                List.of(required(1,1,1)),Set.of(eligible(teacher,subject)),Set.of(),Set.of()));
        assertTrue(report.violations().stream().anyMatch(v->v.rule().equals("LabRoomRule")));
    }

    @Test
    void enforcesConfiguredConsecutivePeriodBlocks() {
        Faculty teacher=faculty(1,"F01",20);
        Section section=section(1,1,"A",20);
        Subject blockSubject=new Subject(1,"T1",1,SubjectKind.THEORY,RoomKind.CLASSROOM,2);
        List<TimetableEntry> split=List.of(
                entry(1,1,section,blockSubject,teacher,room(1,RoomKind.CLASSROOM,30),1,1),
                entry(2,1,section,blockSubject,teacher,room(2,RoomKind.CLASSROOM,30),2,1));
        ValidationReport invalid=new ValidationEngine().validateYear(timetable(split,List.of(teacher),
                List.of(new RequiredHours(1,1,1,2)),Set.of(eligible(teacher,blockSubject)),Set.of(),Set.of()));
        assertTrue(invalid.violations().stream().anyMatch(v->v.rule().equals("ConsecutivePeriodsRule")));

        List<TimetableEntry> consecutive=List.of(
                entry(1,1,section,blockSubject,teacher,room(1,RoomKind.CLASSROOM,30),1,1),
                entry(2,1,section,blockSubject,teacher,room(2,RoomKind.CLASSROOM,30),1,2));
        ValidationReport valid=new ValidationEngine().validateYear(timetable(consecutive,List.of(teacher),
                List.of(new RequiredHours(1,1,1,2)),Set.of(eligible(teacher,blockSubject)),Set.of(),Set.of()));
        assertTrue(valid.isValid());
    }

    @Test
    void draftValidationAllowsPartialHoursButStillRejectsUnallocatedSubjects() {
        Faculty teacher=faculty(1,"F01",10);
        Section division=section(1,1,"A",20);
        Subject allocated=subject(1,1,"T1",SubjectKind.THEORY);
        TimetableEntry firstPeriod=entry(1,1,division,allocated,teacher,room(1,RoomKind.CLASSROOM,30),1,1);
        Timetable partial=timetable(List.of(firstPeriod),List.of(teacher),List.of(new RequiredHours(1,1,1,3)),
                Set.of(eligible(teacher,allocated)),Set.of(),Set.of());
        assertTrue(new ValidationEngine().validateYearDraft(partial).isValid());
        assertTrue(new ValidationEngine().validateYear(partial).violations().stream().anyMatch(v->v.rule().equals("RequiredHoursRule")));

        Subject notAllocated=subject(2,1,"T2",SubjectKind.THEORY);
        TimetableEntry invalid=entry(2,1,division,notAllocated,teacher,room(2,RoomKind.CLASSROOM,30),1,2);
        Timetable unallocated=timetable(List.of(invalid),List.of(teacher),List.of(required(1,1,1)),
                Set.of(eligible(teacher,notAllocated)),Set.of(),Set.of());
        assertTrue(new ValidationEngine().validateYearDraft(unallocated).violations().stream()
                .anyMatch(v->v.rule().equals("AllocatedSubjectRule")));
    }

    @Test
    void repeatedObjectDoesNotClashWithItselfAndNullInputIsRejected() {
        TimetableEntry same = entry(1, 1, section(1, 1, "A", 24), subject(1, 1, "S1", SubjectKind.THEORY),
                faculty(1, "F01", 10), room(1, RoomKind.CLASSROOM, 30), 1, 1);
        Timetable duplicateReference = timetable(List.of(same, same), List.of(same.faculty()), List.of(), Set.of(), Set.of(), Set.of());
        assertTrue(new FacultyClashRule().validate(duplicateReference).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new ValidationEngine().validateYear(null));
        assertThrows(IllegalArgumentException.class, () -> new Faculty(1, null, 10));
    }

    @Test
    void reportsRuleFailureAndContinuesRunningRemainingRules() {
        ValidationRule brokenRule = new ValidationRule() {
            @Override public List<Violation> validate(Timetable timetable) { throw new IllegalStateException("broken"); }
            @Override public String ruleId() { return "BrokenRule"; }
        };
        ValidationRule laterRule = new ValidationRule() {
            @Override public List<Violation> validate(Timetable timetable) {
                return List.of(new Violation("LaterRule", ViolationSeverity.HARD, 1, null, null,
                        null, null, null, null, "Still evaluated."));
            }
        };

        ValidationReport report = new ValidationEngine(List.of(brokenRule, laterRule)).validateYear(cleanTimetable());
        assertEquals(Set.of("BrokenRule"), report.failedRuleIds());
        assertEquals("LaterRule", report.violations().getFirst().rule());
        assertFalse(report.isValid());
    }

    @Test
    void publishGateListsStaleValidationAndOtherBlockingReasons() {
        PublishGate gate = new PublishGate();
        ValidationReport report = new ValidationReport(List.of(), Set.of(), java.time.Instant.now());
        PublishBlockedException blocked = assertThrows(PublishBlockedException.class,
                () -> gate.check(new PublishContext(report, false, false, true, false)));
        assertEquals(4, blocked.reasons().size());
        assertTrue(blocked.reasons().stream().anyMatch(reason -> reason.contains("stale")));
    }

    private static Timetable cleanTimetable() {
        TimetableEntry entry = entry(1, 1, section(1, 1, "A", 24), subject(1, 1, "S1", SubjectKind.THEORY),
                faculty(1, "F01", 8), room(1, RoomKind.CLASSROOM, 30), 1, 1);
        return timetable(List.of(entry), List.of(entry.faculty()), List.of(required(1, 1, 1)),
                Set.of(eligible(entry.faculty(), entry.subject())), Set.of(), Set.of());
    }

    private static Timetable timetable(List<TimetableEntry> entries, List<Faculty> faculty,
                                       List<RequiredHours> requirements, Set<EligibilityPair> eligibility,
                                       Set<FacultySlot> unavailable, Set<NonTeachingSlot> nonTeaching) {
        int targetYear = entries.isEmpty() ? (requirements.isEmpty() ? 1 : requirements.getFirst().yearNo())
                : entries.getFirst().yearNo();
        return new Timetable(targetYear, entries, faculty, requirements, unavailable, nonTeaching, eligibility, 5, 7);
    }

    private static Faculty faculty(long id, String code, int maxHours) { return new Faculty(id, code, maxHours); }
    private static Section section(long id, int year, String code, int strength) { return new Section(id, year, code, strength); }
    private static Subject subject(long id, int year, String code, SubjectKind kind) { return new Subject(id, code, year, kind); }
    private static Room room(long id, RoomKind kind, int capacity) { return new Room(id, "R" + id, kind, capacity); }
    private static RequiredHours required(int year, long divisionId, long subjectId) {
        return new RequiredHours(year, divisionId, subjectId, 1);
    }
    private static EligibilityPair eligible(Faculty faculty, Subject subject) { return new EligibilityPair(faculty.id(), subject.id()); }
    private static TimetableEntry entry(long id, int year, Section section, Subject subject, Faculty faculty,
                                        Room room, int day, int period) {
        return new TimetableEntry(id, year, section, subject, faculty, room, day, period);
    }
}
