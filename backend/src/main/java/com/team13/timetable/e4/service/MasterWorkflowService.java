package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.*;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e1.model.AllocationSnapshot;
import com.team13.timetable.e1.service.AllocationVersionService;
import com.team13.timetable.e3.domain.*;
import com.team13.timetable.e3.service.ValidationEngine;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service
public class MasterWorkflowService {
    private final JdbcTemplate jdbc;
    private final AllocationVersionService allocations;
    private final ValidationEngine validator = new ValidationEngine();

    public MasterWorkflowService(JdbcTemplate jdbc, AllocationVersionService allocations) {
        this.jdbc = jdbc; this.allocations = allocations;
    }

    @Transactional
    public ValidationResponseDto validate(long termId, ApiPrincipal actor) {
        List<YearVersion> years = submittedVersions(termId);
        if (years.size() != 4) throw new IllegalStateException("All four years must be submitted before combined validation.");
        Timetable combined = combinedTimetable(termId, actor.departmentId(), years);
        ValidationReport report = validator.validateCombined(combined);
        jdbc.update("INSERT INTO master_timetable (term_id, status, combined_validation_run_id) VALUES (?, 'NOT_READY', NULL) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)", termId);
        long masterId = jdbc.queryForObject("SELECT id FROM master_timetable WHERE term_id=?", Long.class, termId);
        jdbc.update("INSERT INTO validation_run (term_id, year_no, is_combined, run_status, created_by) VALUES (?, NULL, TRUE, ?, ?)",
                termId, !report.failedRuleIds().isEmpty() ? "RULE_FAILED" : report.isValid() ? "PASSED" : "FAILED", actor.userId());
        long validationId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (YearVersion year : years) {
            AllocationSnapshot allocation = allocations.latestApproved(termId, year.yearNo())
                    .orElseThrow(() -> new AllocationNotFoundException("Year " + year.yearNo() + " has no HOD allocation."));
            String combinedFingerprint = hash(year.fingerprint() + ":" + allocation.fingerprint());
            jdbc.update("INSERT INTO validation_run_year (validation_run_id, year_no, timetable_version_id, source_fingerprint) VALUES (?, ?, ?, ?)",
                    validationId, year.yearNo(), year.versionId(), combinedFingerprint);
        }
        for (Violation violation : report.violations()) {
            jdbc.update("""
                    INSERT INTO violation (validation_run_id, rule_id, severity, year_no, other_year_no, division_id,
                        resource_type, resource_id, day_no, period_no, message)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, validationId, violation.rule(), violation.severity().name(), violation.yearNo(), violation.otherYearNo(),
                    violation.divisionId(), violation.resourceType(), violation.resourceId(), violation.dayNo(), violation.periodNo(), violation.message());
        }
        String newStatus = report.isValid() ? "AWAITING_HOD_APPROVAL" : "VALIDATION_FAILED";
        jdbc.update("UPDATE master_timetable SET status=?, combined_validation_run_id=?, row_version=row_version+1 WHERE id=?",
                newStatus, validationId, masterId);
        audit(actor, "COMBINED_VALIDATION_" + (report.isValid() ? "PASSED" : "FAILED"), "VALIDATION_RUN", Long.toString(validationId));
        return ValidationResponseDto.from(report);
    }

    @Transactional
    public MasterStatusDto approve(long termId, String decision, String remarks, List<Integer> reopenYears, ApiPrincipal actor) {
        Long masterId = masterId(termId);
        Master master = master(masterId);
        requireFreshApproval(termId, master);
        if ("APPROVED".equals(decision)) {
            jdbc.update("INSERT INTO approval_record (master_timetable_id, acted_by, decision, remarks) VALUES (?, ?, 'APPROVED', ?)", masterId, actor.userId(), remarks);
            jdbc.update("UPDATE master_timetable SET status='APPROVED', row_version=row_version+1 WHERE id=?", masterId);
            audit(actor, "MASTER_APPROVED", "MASTER_TIMETABLE", Long.toString(masterId));
            return status(termId);
        }
        Set<Integer> uniqueYears = new LinkedHashSet<>(reopenYears);
        if (uniqueYears.isEmpty() || uniqueYears.size() != reopenYears.size()) throw new IllegalArgumentException("Select one or more distinct years to reopen.");
        if (uniqueYears.stream().anyMatch(year -> year < 1 || year > 4)) throw new IllegalArgumentException("Reopened years must be between 1 and 4.");
        for (int year : uniqueYears) {
            Integer submitted = jdbc.queryForObject("SELECT COUNT(*) FROM year_timetable WHERE term_id=? AND year_no=? AND status='SUBMITTED'", Integer.class, termId, year);
            if (submitted == null || submitted == 0) throw new IllegalStateException("Only submitted years can be selected for reopening.");
        }
        jdbc.update("INSERT INTO approval_record (master_timetable_id, acted_by, decision, remarks) VALUES (?, ?, 'REJECTED', ?)", masterId, actor.userId(), remarks);
        long approvalId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (int year : uniqueYears) {
            jdbc.update("INSERT INTO approval_record_reopened_year (approval_record_id, year_no) VALUES (?, ?)", approvalId, year);
            jdbc.update("UPDATE year_timetable SET status='REOPENED', row_version=row_version+1 WHERE term_id=? AND year_no=? AND status='SUBMITTED'", termId, year);
            jdbc.update("UPDATE year_timetable SET status='REVALIDATION_REQUIRED', row_version=row_version+1 WHERE term_id=? AND year_no>? AND status='SUBMITTED'", termId, year);
        }
        jdbc.update("UPDATE master_timetable SET status='VALIDATION_FAILED', row_version=row_version+1 WHERE id=?", masterId);
        audit(actor, "MASTER_REJECTED", "MASTER_TIMETABLE", Long.toString(masterId));
        return status(termId);
    }

    @Transactional
    public MasterStatusDto publish(long termId, ApiPrincipal actor) {
        Long masterId = masterId(termId);
        Master master = master(masterId);
        if (!"APPROVED".equals(master.status())) throw new IllegalStateException("The HOD must approve the current combined validation before publication.");
        requireFreshApproval(termId, master);
        List<YearVersion> years = submittedVersions(termId);
        int versionNo = master.versionNo() + 1;
        String fingerprint = hash(years.stream().map(YearVersion::fingerprint).reduce((a,b)->a+":"+b).orElse(""));
        jdbc.update("INSERT INTO master_version (master_timetable_id, version_no, fingerprint, created_by) VALUES (?, ?, ?, ?)",
                masterId, versionNo, fingerprint, actor.userId());
        long versionId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (YearVersion year : years) {
            jdbc.update("INSERT INTO master_version_year (master_version_id, year_no, timetable_version_id, source_fingerprint) VALUES (?, ?, ?, ?)",
                    versionId, year.yearNo(), year.versionId(), year.fingerprint());
        }
        jdbc.update("UPDATE master_timetable SET status='PUBLISHED', current_version_no=?, row_version=row_version+1 WHERE id=?", versionNo, masterId);
        audit(actor, "MASTER_PUBLISHED", "MASTER_VERSION", Long.toString(versionId));
        return status(termId);
    }

    public MasterStatusDto status(long termId) {
        List<MasterStatusDto> rows = jdbc.query("SELECT status,current_version_no,combined_validation_run_id FROM master_timetable WHERE term_id=?",
                (row, index) -> new MasterStatusDto(termId, row.getString(1), row.getInt(2), (Long) row.getObject(3)), termId);
        return rows.isEmpty() ? new MasterStatusDto(termId, "NOT_READY", 0, null) : rows.getFirst();
    }

    private void requireFreshApproval(long termId, Master master) {
        if (!"AWAITING_HOD_APPROVAL".equals(master.status()) && !"APPROVED".equals(master.status())) {
            throw new IllegalStateException("A fresh passing combined validation is required for HOD approval.");
        }
        if (master.validationId() == null) throw new IllegalStateException("No combined validation is recorded.");
        Integer validationCount = jdbc.queryForObject("SELECT COUNT(*) FROM validation_run WHERE id=? AND run_status='PASSED' AND is_combined=TRUE", Integer.class, master.validationId());
        if (validationCount == null || validationCount != 1) throw new IllegalStateException("Combined validation did not pass.");
        List<YearVersion> current = submittedVersions(termId);
        if (current.size() != 4) throw new IllegalStateException("All four years must remain submitted.");
        for (YearVersion year : current) {
            String recorded = jdbc.queryForObject("SELECT source_fingerprint FROM validation_run_year WHERE validation_run_id=? AND year_no=?",
                    String.class, master.validationId(), year.yearNo());
            AllocationSnapshot allocation = allocations.latestApproved(termId, year.yearNo()).orElseThrow();
            if (!recorded.equals(hash(year.fingerprint() + ":" + allocation.fingerprint()))) {
                throw new IllegalStateException("Combined validation is stale because a timetable or HOD allocation changed.");
            }
        }
    }

    private Timetable combinedTimetable(long termId, long departmentId, List<YearVersion> years) {
        List<Faculty> faculty = jdbc.query("""
                SELECT f.id,f.faculty_code,c.max_weekly_hours FROM faculty f JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                WHERE f.department_id=? AND f.active=TRUE
                """, (row,index)->new Faculty(row.getLong(1),row.getString(2),row.getInt(3)), termId,departmentId);
        List<Subject> subjects = jdbc.query("SELECT id,subject_code,year_no,subject_type,COALESCE(required_room_type,IF(subject_type='LAB','LAB','CLASSROOM')),required_consecutive_periods FROM subject WHERE department_id=? AND active=TRUE",
                (row,index)->new Subject(row.getLong(1),row.getString(2),row.getInt(3),"LAB".equals(row.getString(4))?SubjectKind.LAB:SubjectKind.THEORY,"LAB".equals(row.getString(5))?RoomKind.LAB:RoomKind.CLASSROOM,row.getInt(6)),departmentId);
        List<Section> sections = jdbc.query("SELECT id,year_no,division_code,strength FROM division WHERE department_id=? AND active=TRUE",
                (row,index)->new Section(row.getLong(1),row.getInt(2),row.getString(3),row.getInt(4)),departmentId);
        List<Room> rooms = jdbc.query("SELECT id,room_code,room_type,capacity FROM room WHERE department_id=? AND active=TRUE",
                (row,index)->new Room(row.getLong(1),row.getString(2),"LAB".equals(row.getString(3))?RoomKind.LAB:RoomKind.CLASSROOM,row.getInt(4)),departmentId);
        List<TimetableEntry> entries = new ArrayList<>();
        for (YearVersion year : years) {
            entries.addAll(jdbc.query("""
                    SELECT e.id,e.division_id,e.subject_id,e.faculty_id,e.room_id,e.day_no,e.period_no,e.required_consecutive_periods
                    FROM timetable_version_entry e WHERE e.timetable_version_id=?
                    """, (row,index)->{
                        Section section=find(sections,row.getLong(2),"division");
                        Subject subject=find(subjects,row.getLong(3),"subject");
                        Subject sessionSubject=new Subject(subject.id(),subject.code(),subject.yearNo(),subject.kind(),subject.requiredRoomKind(),row.getInt(8));
                        return new TimetableEntry(row.getLong(1), year.yearNo(), section, sessionSubject,
                                find(faculty,row.getLong(4),"faculty"), find(rooms,row.getLong(5),"room"),row.getInt(6),row.getInt(7));
                    },year.versionId()));
        }
        List<RequiredHours> required = new ArrayList<>();
        for (int year=1;year<=4;year++) {
            int requiredYear = year;
            AllocationSnapshot allocation=allocations.latestApproved(termId,requiredYear).orElseThrow(()->new AllocationNotFoundException("Every year needs an HOD allocation before combined validation."));
            allocation.assignments().forEach(a->required.add(new RequiredHours(requiredYear,a.divisionId(),a.subjectId(),a.weeklyHours())));
        }
        var eligibility=jdbc.query("SELECT e.faculty_id,e.subject_id FROM faculty_subject_eligibility e JOIN faculty f ON f.id=e.faculty_id WHERE f.department_id=?",
                (row,index)->new EligibilityPair(row.getLong(1),row.getLong(2)),departmentId).stream().collect(java.util.stream.Collectors.toSet());
        var unavailable=jdbc.query("SELECT faculty_id,day_no,period_no FROM faculty_availability WHERE term_id=? AND availability_type='UNAVAILABLE'",
                (row,index)->new FacultySlot(row.getLong(1),row.getInt(2),row.getInt(3)),termId).stream().collect(java.util.stream.Collectors.toSet());
        var nonTeaching=jdbc.query("SELECT n.day_no,n.period_no FROM non_teaching_period n JOIN term_year_config c ON c.id=n.term_year_config_id WHERE c.term_id=?",
                (row,index)->new NonTeachingSlot(row.getInt(1),row.getInt(2)),termId).stream().collect(java.util.stream.Collectors.toSet());
        Integer days=jdbc.queryForObject("SELECT MAX(working_days_per_week) FROM term_year_config WHERE term_id=?",Integer.class,termId);
        Integer periods=jdbc.queryForObject("SELECT MAX(periods_per_day) FROM term_year_config WHERE term_id=?",Integer.class,termId);
        return new Timetable(4,entries,faculty,required,unavailable,nonTeaching,eligibility,days,periods);
    }

    private List<YearVersion> submittedVersions(long termId) {
        return jdbc.query("""
                SELECT y.year_no,v.id,v.fingerprint FROM year_timetable y JOIN timetable_version v
                ON v.year_timetable_id=y.id AND v.version_no=y.current_version_no WHERE y.term_id=? AND y.status='SUBMITTED' ORDER BY y.year_no
                """, (row,index)->new YearVersion(row.getInt(1),row.getLong(2),row.getString(3)),termId);
    }
    private Long masterId(long termId) {
        List<Long> ids=jdbc.query("SELECT id FROM master_timetable WHERE term_id=?",(row,index)->row.getLong(1),termId);
        if(ids.isEmpty()) throw new IllegalStateException("Run combined validation before HOD review.");
        return ids.getFirst();
    }
    private Master master(long id) {
        return jdbc.queryForObject("SELECT status,current_version_no,combined_validation_run_id FROM master_timetable WHERE id=?",
                (row,index)->new Master(row.getString(1),row.getInt(2),(Long)row.getObject(3)),id);
    }
    private void audit(ApiPrincipal actor,String action,String type,String id) {
        jdbc.update("INSERT INTO audit_log (department_id,actor_user_id,action,entity_type,entity_id) VALUES (?,?,?,?,?)",actor.departmentId(),actor.userId(),action,type,id);
    }
    private static <T> T find(List<T> items,long id,String kind) {
        return items.stream().filter(item->switch(item) {
            case Faculty f -> f.id()==id;
            case Subject s -> s.id()==id;
            case Section s -> s.id()==id;
            case Room r -> r.id()==id;
            default -> false;
        }).findFirst().orElseThrow(()->new IllegalStateException("Published year references unknown "+kind+" "+id+"."));
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(Exception impossible){throw new IllegalStateException("SHA-256 is required.",impossible);}
    }
    private record YearVersion(int yearNo,long versionId,String fingerprint) { }
    private record Master(String status,int versionNo,Long validationId) { }
}
