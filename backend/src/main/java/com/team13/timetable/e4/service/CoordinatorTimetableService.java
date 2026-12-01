package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.ConstraintSnapshot;
import com.team13.timetable.common.dto.GenerationResult;
import com.team13.timetable.common.dto.TimetableEditRequest;
import com.team13.timetable.common.dto.TimetableAssignmentRequest;
import com.team13.timetable.common.dto.TimetableEntryDto;
import com.team13.timetable.common.dto.TimetableResetResponse;
import com.team13.timetable.common.dto.YearStatusDto;
import com.team13.timetable.common.dto.GenerationRunResponse;
import com.team13.timetable.common.dto.RoomTypeDto;
import com.team13.timetable.common.dto.SubjectTypeDto;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e1.model.AllocationSnapshot;
import com.team13.timetable.e1.service.AllocationVersionService;
import com.team13.timetable.e3.domain.*;
import com.team13.timetable.e3.service.ValidationEngine;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** E4 coordinator orchestration; E2 remains a database-independent CSP solver. */
@Service
public class CoordinatorTimetableService {
    private final JdbcTemplate jdbc;
    private final AllocationVersionService allocations;
    private final ValidationEngine validator = new ValidationEngine();
    private final TransactionTemplate readSnapshot;
    private final TransactionTemplate writeSnapshot;

    public CoordinatorTimetableService(JdbcTemplate jdbc, AllocationVersionService allocations,
                                       PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.allocations = allocations;
        this.readSnapshot = new TransactionTemplate(transactions);
        this.readSnapshot.setReadOnly(true);
        this.readSnapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.writeSnapshot = new TransactionTemplate(transactions);
    }

    public GenerationRunResponse generate(long termId, int year, ApiPrincipal actor, UUID runId) {
        ConstraintSnapshot snapshot = readSnapshot.execute(status -> loadSnapshot(termId, actor.departmentId(), year));
        java.time.Instant startedAt = java.time.Instant.now();
        GenerationResult result = new com.team13.timetable.e2.service.TimetableGenerator().generate(snapshot);
        GenerationResult persisted = writeSnapshot.execute(status -> saveGeneration(runId, snapshot, result, actor, startedAt));
        return new GenerationRunResponse(runId, persisted);
    }

    public List<TimetableEntryDto> entries(long termId, int year, long departmentId) {
        Year row = getYear(termId, year);
        ensureDepartment(termId, departmentId);
        return readEntries(row.id(), year, departmentId);
    }

    @Transactional
    public TimetableEntryDto edit(long termId, int year, long entryId, long departmentId,
                                  TimetableAssignmentRequest request, ApiPrincipal actor) {
        ensureDepartment(termId, departmentId);
        Year row = lockYear(termId, year);
        row = prepareCoordinatorEdit(termId, year, row, actor);
        requireEditable(row);
        List<TimetableEntryDto> before = readEntries(row.id(), year, departmentId);
        TimetableEntryDto current=before.stream().filter(entry -> entry.id()==entryId).findFirst()
                .orElseThrow(()->new AllocationNotFoundException("Timetable entry does not exist in this year draft."));
        EntryBlock oldBlock=blockForEntry(entryId,row.id());
        int blockStart=blockStart(oldBlock,row.id());
        int blockEnd=blockStart+oldBlock.requiredConsecutivePeriods()-1;
        int periods=jdbc.queryForObject("SELECT periods_per_day FROM term_year_config WHERE term_id=? AND year_no=?",Integer.class,termId,year);
        int consecutivePeriods=request.consecutivePeriods()>0?request.consecutivePeriods():current.requiredConsecutivePeriods();
        if(request.periodNo()+consecutivePeriods-1>periods)throw new IllegalArgumentException("The consecutive session extends past the last period of the day.");
        List<TimetableEntryDto> proposed=new ArrayList<>(before.stream().filter(entry->!(entry.divisionId()==current.divisionId()
                &&entry.subjectId()==current.subjectId()&&entry.dayNo()==current.dayNo()&&entry.periodNo()>=blockStart&&entry.periodNo()<=blockEnd)).toList());
        List<TimetableEditRequest> newSlots=new ArrayList<>();
        for(int offset=0;offset<consecutivePeriods;offset++){
            TimetableEditRequest slot=new TimetableEditRequest(request.divisionId(),request.subjectId(),request.facultyId(),request.roomId(),request.dayNo(),request.periodNo()+offset);
            newSlots.add(slot);
            proposed.add(entryDetails(0,year,termId,departmentId,slot,consecutivePeriods));
        }
        requireValid(validator.validateYearDraft(validationTimetable(termId,departmentId,year,proposed)));
        jdbc.update("DELETE FROM timetable_entry WHERE year_timetable_id=? AND division_id=? AND subject_id=? AND day_no=? AND period_no BETWEEN ? AND ?",
                row.id(),current.divisionId(),current.subjectId(),current.dayNo(),blockStart,blockEnd);
        List<Long> ids=new ArrayList<>();
        for(TimetableEditRequest slot:newSlots){
            jdbc.update("INSERT INTO timetable_entry (year_timetable_id, division_id, subject_id, faculty_id, room_id, day_no, period_no, required_consecutive_periods) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    row.id(),slot.divisionId(),slot.subjectId(),request.facultyId(),slot.roomId(),slot.dayNo(),slot.periodNo(),consecutivePeriods);
            ids.add(jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class));
        }
        jdbc.update("UPDATE year_timetable SET status='IN_PROGRESS', row_version=row_version+1 WHERE id=?", row.id());
        audit(actor, "TIMETABLE_SESSION_EDITED", "TIMETABLE_ENTRY", ids.toString(), year);
        TimetableEditRequest first=newSlots.getFirst();
        return entryDetails(ids.getFirst(),year,termId,departmentId,first,consecutivePeriods);
    }

    @Transactional
    public TimetableEntryDto assign(long termId, int year, long departmentId, TimetableAssignmentRequest request, ApiPrincipal actor) {
        ensureDepartment(termId, departmentId);
        Year row = lockYear(termId, year);
        row = prepareCoordinatorEdit(termId, year, row, actor);
        requireEditable(row);
        Integer periods = jdbc.queryForObject("SELECT periods_per_day FROM term_year_config WHERE term_id=? AND year_no=?", Integer.class, termId, year);
        TimetableEditRequest firstSlot = new TimetableEditRequest(request.divisionId(), request.subjectId(), request.facultyId(),
                request.roomId(), request.dayNo(), request.periodNo());
        TimetableEntryDto first = entryDetails(0, year, termId, departmentId, firstSlot);
        int consecutivePeriods = request.consecutivePeriods() > 0 ? request.consecutivePeriods() : first.requiredConsecutivePeriods();
        if (request.periodNo() + consecutivePeriods - 1 > periods) {
            throw new IllegalArgumentException("The consecutive session extends past the last period of the day.");
        }
        List<TimetableEntryDto> before = readEntries(row.id(), year, departmentId);
        List<TimetableEntryDto> proposed = new ArrayList<>(before);
        List<Long> entryIds = new ArrayList<>();
        for (int offset = 0; offset < consecutivePeriods; offset++) {
            int periodNo = request.periodNo() + offset;
            TimetableEditRequest slot = new TimetableEditRequest(request.divisionId(), request.subjectId(), request.facultyId(),
                    request.roomId(), request.dayNo(), periodNo);
            TimetableEntryDto addition = entryDetails(0, year, termId, departmentId, slot, consecutivePeriods);
            proposed.add(addition);
        }
        requireValid(validator.validateYearDraft(validationTimetable(termId, departmentId, year, proposed)));
        for (int offset = 0; offset < consecutivePeriods; offset++) {
            jdbc.update("INSERT INTO timetable_entry (year_timetable_id, division_id, subject_id, faculty_id, room_id, day_no, period_no, required_consecutive_periods) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    row.id(), request.divisionId(), request.subjectId(), request.facultyId(), request.roomId(), request.dayNo(), request.periodNo() + offset, consecutivePeriods);
            entryIds.add(jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
        }
        jdbc.update("UPDATE year_timetable SET status='IN_PROGRESS', row_version=row_version+1 WHERE id=?", row.id());
        audit(actor, "TIMETABLE_SESSION_ASSIGNED", "TIMETABLE_ENTRY", entryIds.toString(), year);
        return entryDetails(entryIds.getFirst(), year, termId, departmentId, firstSlot, consecutivePeriods);
    }

    @Transactional
    public void clearEntry(long termId, int year, long entryId, long departmentId, ApiPrincipal actor) {
        ensureDepartment(termId, departmentId);
        Year row = lockYear(termId, year);
        row = prepareCoordinatorEdit(termId, year, row, actor);
        requireEditable(row);
        EntryBlock slot=blockForEntry(entryId,row.id());
        int blockStart=blockStart(slot,row.id());
        int blockEnd=blockStart+slot.requiredConsecutivePeriods()-1;
        jdbc.update("DELETE FROM timetable_entry WHERE year_timetable_id=? AND division_id=? AND subject_id=? AND day_no=? AND period_no BETWEEN ? AND ?",
                row.id(),slot.divisionId(),slot.subjectId(),slot.dayNo(),blockStart,blockEnd);
        jdbc.update("UPDATE year_timetable SET status='IN_PROGRESS', row_version=row_version+1 WHERE id=?", row.id());
        audit(actor, "TIMETABLE_SESSION_CLEARED", "TIMETABLE_ENTRY", slot.divisionId()+":"+slot.subjectId()+":"+slot.dayNo()+":"+blockStart, year);
    }

    private EntryBlock blockForEntry(long entryId,long timetableId) {
        List<EntryBlock> selected = jdbc.query("""
                SELECT e.division_id,e.subject_id,e.day_no,e.period_no,e.required_consecutive_periods
                FROM timetable_entry e JOIN subject s ON s.id=e.subject_id
                WHERE e.id=? AND e.year_timetable_id=?
                """,(rs,i)->new EntryBlock(rs.getLong(1),rs.getLong(2),rs.getInt(3),rs.getInt(4),rs.getInt(5)),entryId,timetableId);
        if (selected.isEmpty()) throw new AllocationNotFoundException("Timetable entry was not found in this year.");
        return selected.getFirst();
    }

    private int blockStart(EntryBlock slot,long timetableId) {
        List<BlockPeriod> periods=jdbc.query("SELECT period_no,required_consecutive_periods FROM timetable_entry WHERE year_timetable_id=? AND division_id=? AND subject_id=? AND day_no=? ORDER BY period_no",
                (rs,i)->new BlockPeriod(rs.getInt(1),rs.getInt(2)),timetableId,slot.divisionId(),slot.subjectId(),slot.dayNo());
        for (int index=0; index<periods.size();) {
            BlockPeriod first=periods.get(index); int length=first.requiredConsecutivePeriods();
            boolean complete=index+length<=periods.size();
            for(int offset=0;complete&&offset<length;offset++){
                BlockPeriod period=periods.get(index+offset);
                complete=period.periodNo()==first.periodNo()+offset&&period.requiredConsecutivePeriods()==length;
            }
            if(complete){
                if(slot.periodNo()>=first.periodNo()&&slot.periodNo()<first.periodNo()+length)return first.periodNo();
                index+=length;
            } else index++;
        }
        return slot.periodNo();
    }

    @Transactional
    public ValidationReport validateYear(long termId, int year, long departmentId) {
        return validateYear(termId, year, departmentId, true);
    }

    @Transactional
    public ValidationReport validateYear(long termId, int year, long departmentId, boolean updateWorkflowStatus) {
        ensureDepartment(termId, departmentId);
        Year row = lockYear(termId, year);
        List<TimetableEntryDto> entries = readEntries(row.id(), year, departmentId);
        ValidationReport report = validator.validateYear(validationTimetable(termId, departmentId, year, entries));
        if (updateWorkflowStatus) {
            jdbc.update("UPDATE year_timetable SET status=CASE WHEN status='NOT_STARTED' OR (status='REVALIDATION_REQUIRED' AND ?) THEN 'IN_PROGRESS' ELSE status END WHERE id=?", report.isValid(), row.id());
        }
        return report;
    }

    @Transactional
    public YearStatusDto submit(long termId, int year, long departmentId, ApiPrincipal actor) {
        ensureDepartment(termId, departmentId);
        lockPriorYears(termId, year);
        requirePriorYearsSubmitted(termId, year);
        Year row = lockYear(termId, year);
        requireEditable(row);
        List<TimetableEntryDto> entries = readEntries(row.id(), year, departmentId);
        ValidationReport report = validator.validateYear(validationTimetable(termId, departmentId, year, entries));
        requireValid(report);
        AllocationSnapshot allocation = allocations.latestApproved(termId, year)
                .orElseThrow(() -> new AllocationNotFoundException("No approved HOD allocation exists for this year."));
        String fingerprint = fingerprint(entries);
        int versionNo = row.versionNo() + 1;
        jdbc.update("INSERT INTO timetable_version (year_timetable_id, version_no, fingerprint, created_by) VALUES (?, ?, ?, ?)",
                row.id(), versionNo, fingerprint, actor.userId());
        long versionId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (TimetableEntryDto entry : entries) {
            jdbc.update("""
                    INSERT INTO timetable_version_entry (timetable_version_id, division_id, subject_id, faculty_id, room_id, day_no, period_no, required_consecutive_periods)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)""", versionId, entry.divisionId(), entry.subjectId(), entry.facultyId(),
                    entry.roomId(), entry.dayNo(), entry.periodNo(), entry.requiredConsecutivePeriods());
        }
        jdbc.update("UPDATE year_timetable SET status='SUBMITTED', current_version_no=?, fingerprint=?, row_version=row_version+1 WHERE id=?",
                versionNo, fingerprint, row.id());
        audit(actor, "YEAR_SUBMITTED", "YEAR_TIMETABLE", Long.toString(row.id()), year);
        return new YearStatusDto(year, "SUBMITTED", versionNo, fingerprint);
    }

    @Transactional
    public YearStatusDto reopen(long termId, int year, ApiPrincipal actor) {
        ensureDepartment(termId, actor.departmentId());
        Year row = lockYear(termId, year);
        if (!"SUBMITTED".equals(row.status()) && !"REVALIDATION_REQUIRED".equals(row.status())) {
            throw new IllegalStateException("Only a submitted year can be reopened.");
        }
        jdbc.update("UPDATE year_timetable SET status='REOPENED', row_version=row_version+1 WHERE id=?", row.id());
        jdbc.update("UPDATE year_timetable SET status='REVALIDATION_REQUIRED', row_version=row_version+1 WHERE term_id=? AND year_no>? AND status='SUBMITTED'", termId, year);
        jdbc.update("UPDATE master_timetable SET status='VALIDATION_FAILED', row_version=row_version+1 WHERE term_id=?", termId);
        audit(actor, "YEAR_REOPENED", "YEAR_TIMETABLE", Long.toString(row.id()), year);
        return new YearStatusDto(year, "REOPENED", row.versionNo(), row.fingerprint());
    }

    @Transactional
    public TimetableResetResponse resetForManualAssignment(long termId, ApiPrincipal actor) {
        ensureDepartment(termId, actor.departmentId());
        jdbc.query("SELECT id FROM semester_term WHERE id=? AND department_id=? FOR UPDATE",
                (rs,index)->rs.getLong(1), termId, actor.departmentId());
        jdbc.query("SELECT id FROM year_timetable WHERE term_id=? ORDER BY year_no FOR UPDATE",
                (rs,index)->rs.getLong(1), termId);
        int slotsCleared = jdbc.update("DELETE e FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id WHERE y.term_id=?", termId);
        int yearsReset = jdbc.update("UPDATE year_timetable SET status='IN_PROGRESS', row_version=row_version+1 WHERE term_id=?", termId);
        jdbc.update("UPDATE master_timetable SET status='NOT_READY', combined_validation_run_id=NULL, row_version=row_version+1 WHERE term_id=?", termId);
        auditTerm(actor, "TERM_TIMETABLES_RESET", termId);
        return new TimetableResetResponse(slotsCleared, yearsReset, "NOT_READY");
    }

    public YearStatusDto status(long termId, int year, long departmentId) {
        ensureDepartment(termId, departmentId);
        Year row = getYear(termId, year);
        return new YearStatusDto(year, row.status(), row.versionNo(), row.fingerprint());
    }

    private ConstraintSnapshot loadSnapshot(long termId, long departmentId, int year) {
        requireYear(year);
        ensureDepartment(termId, departmentId);
        requirePriorYearsSubmitted(termId, year);
        AllocationSnapshot allocation = allocations.latestApproved(termId, year)
                .orElseThrow(() -> new AllocationNotFoundException("No approved HOD allocation exists for this year."));
        Config config = jdbc.queryForObject("SELECT working_days_per_week, periods_per_day, generation_timeout_seconds, workload_variance_target FROM term_year_config WHERE term_id=? AND year_no=?",
                (row, index) -> new Config(row.getInt(1), row.getInt(2), row.getInt(3), row.getObject(4) == null ? null : row.getDouble(4)), termId, year);
        List<ConstraintSnapshot.FacultyInput> faculty = jdbc.query("""
                SELECT f.id, f.faculty_code, c.max_weekly_hours, f.active FROM faculty f
                JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=? WHERE f.department_id=? AND f.active=TRUE
                """, (row, index) -> new ConstraintSnapshot.FacultyInput(row.getLong(1), row.getString(2), row.getInt(3), row.getBoolean(4)), termId, departmentId);
        Integer activeFacultyCount = jdbc.queryForObject("SELECT COUNT(*) FROM faculty WHERE department_id=? AND active=TRUE", Integer.class, departmentId);
        if (activeFacultyCount != null && faculty.size() != activeFacultyCount) throw new IllegalStateException("Every active faculty member needs a weekly workload limit for this term.");
        List<ConstraintSnapshot.SubjectInput> subjects = jdbc.query("SELECT id, subject_code, year_no, subject_type,COALESCE(required_room_type,IF(subject_type='LAB','LAB','CLASSROOM')),required_consecutive_periods FROM subject WHERE department_id=? AND year_no=? AND active=TRUE",
                (row, index) -> new ConstraintSnapshot.SubjectInput(row.getLong(1), row.getString(2), row.getInt(3), SubjectTypeDto.valueOf(row.getString(4)), RoomTypeDto.valueOf(row.getString(5)),row.getInt(6)), departmentId, year);
        List<ConstraintSnapshot.DivisionInput> divisions = jdbc.query("SELECT id, year_no, division_code, strength FROM division WHERE department_id=? AND year_no=? AND active=TRUE",
                (row, index) -> new ConstraintSnapshot.DivisionInput(row.getLong(1), row.getInt(2), row.getString(3), row.getInt(4)), departmentId, year);
        List<ConstraintSnapshot.RoomInput> rooms = jdbc.query("SELECT id, room_code, room_type, capacity FROM room WHERE department_id=? AND active=TRUE",
                (row, index) -> new ConstraintSnapshot.RoomInput(row.getLong(1), row.getString(2), RoomTypeDto.valueOf(row.getString(3)), row.getInt(4)), departmentId);
        Set<ConstraintSnapshot.EligibilityInput> eligibility = new HashSet<>(jdbc.query("""
                SELECT e.faculty_id, e.subject_id FROM faculty_subject_eligibility e JOIN faculty f ON f.id=e.faculty_id
                JOIN subject s ON s.id=e.subject_id WHERE f.department_id=? AND f.active=TRUE AND s.active=TRUE
                """, (row, index) -> new ConstraintSnapshot.EligibilityInput(row.getLong(1), row.getLong(2)), departmentId));
        Set<ConstraintSnapshot.FacultyAvailabilityInput> availability = new HashSet<>(jdbc.query("""
                SELECT a.faculty_id, a.day_no, a.period_no, a.availability_type FROM faculty_availability a
                JOIN faculty f ON f.id=a.faculty_id WHERE a.term_id=? AND f.department_id=?
                """, (row, index) -> new ConstraintSnapshot.FacultyAvailabilityInput(row.getLong(1), row.getInt(2), row.getInt(3),
                "PREFERRED".equals(row.getString(4))), termId, departmentId));
        Set<ConstraintSnapshot.SlotInput> nonTeaching = new HashSet<>(jdbc.query("""
                SELECT n.day_no, n.period_no FROM non_teaching_period n JOIN term_year_config c ON c.id=n.term_year_config_id
                WHERE c.term_id=? AND c.year_no=?
                """, (row, index) -> new ConstraintSnapshot.SlotInput(row.getInt(1), row.getInt(2)), termId, year));
        List<TimetableEntryDto> earlierEntries = new ArrayList<>();
        List<ConstraintSnapshot.SourceYearInput> sources = new ArrayList<>();
        for (int sourceYear = 1; sourceYear < year; sourceYear++) {
            SourceVersion source = sourceVersion(termId, sourceYear);
            sources.add(new ConstraintSnapshot.SourceYearInput(sourceYear, source.versionId(), source.fingerprint()));
            earlierEntries.addAll(readVersionEntries(source.versionId(), departmentId));
        }
        List<ConstraintSnapshot.AllocationInput> allocationRows = allocation.assignments().stream()
                .map(item -> new ConstraintSnapshot.AllocationInput(item.divisionId(), item.subjectId(), item.weeklyHours())).toList();
        ensureNoEmptyAllocation(allocationRows);
        return new ConstraintSnapshot(termId, departmentId, year, config.days(), config.periods(), config.timeout(), config.varianceTarget(),
                allocation.versionId(), allocation.fingerprint(), faculty, subjects, divisions, rooms, allocationRows,
                eligibility, availability, nonTeaching, earlierEntries, sources);
    }

    private GenerationResult saveGeneration(UUID runId, ConstraintSnapshot snapshot, GenerationResult result, ApiPrincipal actor, java.time.Instant startedAt) {
        jdbc.query("SELECT id FROM term_year_config WHERE term_id=? AND year_no=? FOR UPDATE", (rs,index)->rs.getLong(1), snapshot.termId(), snapshot.targetYear());
        long yearTimetableId = ensureYear(snapshot.termId(), snapshot.targetYear());
        lockYear(snapshot.termId(), snapshot.targetYear());
        jdbc.query("SELECT id FROM year_timetable WHERE term_id=? AND year_no<? ORDER BY year_no FOR UPDATE", (rs,index)->rs.getLong(1), snapshot.termId(), snapshot.targetYear());
        AllocationSnapshot current = allocations.latestApproved(snapshot.termId(), snapshot.targetYear()).orElse(null);
        Config currentConfig=jdbc.queryForObject("SELECT working_days_per_week,periods_per_day,generation_timeout_seconds,workload_variance_target FROM term_year_config WHERE term_id=? AND year_no=?",
                (row,index)->new Config(row.getInt(1),row.getInt(2),row.getInt(3),row.getObject(4)==null?null:row.getDouble(4)),snapshot.termId(),snapshot.targetYear());
        Set<ConstraintSnapshot.SlotInput> currentNonTeaching=new HashSet<>(jdbc.query("SELECT day_no,period_no FROM non_teaching_period WHERE term_year_config_id=(SELECT id FROM term_year_config WHERE term_id=? AND year_no=?)",
                (row,index)->new ConstraintSnapshot.SlotInput(row.getInt(1),row.getInt(2)),snapshot.termId(),snapshot.targetYear()));
        boolean fresh = current != null && current.versionId() == snapshot.allocationVersionId()
                && currentConfig.days()==snapshot.workingDays() && currentConfig.periods()==snapshot.periodsPerDay()
                && currentConfig.timeout()==snapshot.generationTimeoutSeconds()
                && Objects.equals(currentConfig.varianceTarget(),snapshot.workloadVarianceTarget())
                && currentNonTeaching.equals(snapshot.nonTeachingSlots());
        for (ConstraintSnapshot.SourceYearInput source : snapshot.sourceYears()) {
            SourceVersion now = sourceVersion(snapshot.termId(), source.yearNo());
            fresh &= now.versionId() == source.versionId() && now.fingerprint().equals(source.fingerprint());
        }
        GenerationResult persisted = fresh ? result : new GenerationResult(GenerationResult.Outcome.STALE, List.of(),
                result.allocationVersionId(), result.allocationFingerprint(), result.sourceYears(), 0, 0, 0, 0,
                List.of(), result.nodesExplored(), result.backtracks(), result.elapsedMillis(), List.of("Allocation, calendar configuration, break slots or earlier submitted timetable changed during generation."));
        jdbc.update("""
                INSERT INTO generation_run (id, year_timetable_id, allocation_version_id, allocation_fingerprint, initiated_by, run_status,
                started_at, finished_at, nodes_explored, backtracks, elapsed_millis, score, preference_matches, workload_variance, relaxed_tier, failure_summary)
                VALUES (?, ?, ?, ?, ?, ?, ?, NOW(6), ?, ?, ?, ?, ?, ?, ?, ?)""",
                runId.toString(), yearTimetableId, snapshot.allocationVersionId(), snapshot.allocationFingerprint(), actor.userId(),
                persisted.outcome().name(), java.sql.Timestamp.from(startedAt), persisted.nodesExplored(), persisted.backtracks(), persisted.elapsedMillis(),
                persisted.outcome() == GenerationResult.Outcome.FEASIBLE ? persisted.score() : null,
                persisted.preferenceMatches(), persisted.outcome() == GenerationResult.Outcome.FEASIBLE ? persisted.workloadVariance() : null,
                persisted.relaxationTier(), persisted.blockingConstraints().isEmpty() ? null : String.join("; ", persisted.blockingConstraints()));
        for (ConstraintSnapshot.SourceYearInput source : snapshot.sourceYears()) {
            jdbc.update("INSERT INTO generation_run_source_year (generation_run_id, source_year_no, timetable_version_id, source_fingerprint) VALUES (?, ?, ?, ?)",
                    runId.toString(), source.yearNo(), source.versionId(), source.fingerprint());
        }
        if (persisted.outcome() == GenerationResult.Outcome.FEASIBLE) {
            ValidationReport report = validator.validateYear(toTimetable(snapshot, persisted.entries()));
            requireValid(report);
            Year currentYear = getYear(snapshot.termId(), snapshot.targetYear());
            requireEditable(currentYear);
            jdbc.update("DELETE FROM timetable_entry WHERE year_timetable_id=?", yearTimetableId);
            for (TimetableEntryDto entry : persisted.entries()) {
                jdbc.update("""
                        INSERT INTO timetable_entry (year_timetable_id, division_id, subject_id, faculty_id, room_id, day_no, period_no, required_consecutive_periods)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)""", yearTimetableId, entry.divisionId(), entry.subjectId(), entry.facultyId(),
                        entry.roomId(), entry.dayNo(), entry.periodNo(), entry.requiredConsecutivePeriods());
            }
            jdbc.update("UPDATE year_timetable SET status='IN_PROGRESS', row_version=row_version+1 WHERE id=?", yearTimetableId);
        }
        audit(actor, "GENERATION_" + persisted.outcome(), "GENERATION_RUN", runId.toString(), snapshot.targetYear());
        return persisted;
    }

    private Timetable validationTimetable(long termId, long departmentId, int year, List<TimetableEntryDto> entries) {
        ConstraintSnapshot base = loadValidationSnapshot(termId, departmentId, year);
        return toTimetable(base, entries);
    }

    private ConstraintSnapshot loadValidationSnapshot(long termId, long departmentId, int year) {
        return loadSnapshot(termId, departmentId, year);
    }

    private Timetable toTimetable(ConstraintSnapshot snapshot, List<TimetableEntryDto> targetEntries) {
        List<TimetableEntryDto> allEntries = new ArrayList<>(snapshot.earlierYearEntries());
        allEntries.addAll(targetEntries);
        Map<Long, Faculty> faculty = new HashMap<>();
        snapshot.faculty().forEach(f -> faculty.put(f.id(), new Faculty(f.id(), f.code(), f.maxWeeklyHours())));
        Map<Long, Subject> subjects = new HashMap<>();
        snapshot.subjects().forEach(s -> subjects.put(s.id(), new Subject(s.id(), s.code(), s.yearNo(),
                s.type() == SubjectTypeDto.LAB ? SubjectKind.LAB : SubjectKind.THEORY,
                s.requiredRoomType()==RoomTypeDto.LAB?RoomKind.LAB:RoomKind.CLASSROOM,s.requiredConsecutivePeriods())));
        Map<Long, Section> sections = new HashMap<>();
        snapshot.divisions().forEach(d -> sections.put(d.id(), new Section(d.id(), d.yearNo(), d.code(), d.strength())));
        Map<Long, Room> rooms = new HashMap<>();
        snapshot.rooms().forEach(r -> rooms.put(r.id(), new Room(r.id(), r.code(), r.type() == RoomTypeDto.LAB ? RoomKind.LAB : RoomKind.CLASSROOM, r.capacity())));
        for (TimetableEntryDto entry : allEntries) {
            subjects.putIfAbsent(entry.subjectId(), new Subject(entry.subjectId(), entry.subjectCode(), entry.yearNo(),
                    entry.subjectType() == SubjectTypeDto.LAB ? SubjectKind.LAB : SubjectKind.THEORY,
                    entry.requiredRoomType()==RoomTypeDto.LAB?RoomKind.LAB:RoomKind.CLASSROOM,entry.requiredConsecutivePeriods()));
            sections.putIfAbsent(entry.divisionId(), new Section(entry.divisionId(), entry.yearNo(), entry.divisionCode(), entry.divisionStrength()));
            rooms.putIfAbsent(entry.roomId(), new Room(entry.roomId(), entry.roomCode(), entry.roomType() == RoomTypeDto.LAB ? RoomKind.LAB : RoomKind.CLASSROOM, entry.roomCapacity()));
        }
        List<TimetableEntry> domainEntries = allEntries.stream().map(e -> new TimetableEntry(e.id(), e.yearNo(),
                sections.get(e.divisionId()), new Subject(e.subjectId(),e.subjectCode(),e.yearNo(),e.subjectType()==SubjectTypeDto.LAB?SubjectKind.LAB:SubjectKind.THEORY,e.requiredRoomType()==RoomTypeDto.LAB?RoomKind.LAB:RoomKind.CLASSROOM,e.requiredConsecutivePeriods()), faculty.get(e.facultyId()), rooms.get(e.roomId()),
                e.dayNo(), e.periodNo())).toList();
        List<RequiredHours> required = snapshot.allocations().stream().map(a -> new RequiredHours(snapshot.targetYear(),
                a.divisionId(), a.subjectId(), a.weeklyHours())).toList();
        Set<EligibilityPair> eligible = snapshot.eligibility().stream().map(e -> new EligibilityPair(e.facultyId(), e.subjectId())).collect(java.util.stream.Collectors.toSet());
        Set<FacultySlot> unavailable = snapshot.facultyAvailability().stream().filter(a -> !a.preferred()).map(a -> new FacultySlot(a.facultyId(), a.dayNo(), a.periodNo())).collect(java.util.stream.Collectors.toSet());
        Set<NonTeachingSlot> nonTeaching = snapshot.nonTeachingSlots().stream().map(s -> new NonTeachingSlot(s.dayNo(), s.periodNo())).collect(java.util.stream.Collectors.toSet());
        return new Timetable(snapshot.targetYear(), domainEntries, List.copyOf(faculty.values()), required,
                unavailable, nonTeaching, eligible, snapshot.workingDays(), snapshot.periodsPerDay());
    }

    private List<TimetableEntryDto> readEntries(long timetableId, int year, long departmentId) {
        return jdbc.query("""
                SELECT e.id,e.year_timetable_id,d.id division_id,d.division_code,d.strength,s.id subject_id,s.subject_code,s.subject_type,COALESCE(s.required_room_type,IF(s.subject_type='LAB','LAB','CLASSROOM')) required_room_type,e.required_consecutive_periods,
                       f.id faculty_id,f.faculty_code,c.max_weekly_hours,r.id room_id,r.room_code,r.room_type,r.capacity,e.day_no,e.period_no
                FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id
                JOIN semester_term t ON t.id=y.term_id JOIN division d ON d.id=e.division_id JOIN subject s ON s.id=e.subject_id
                JOIN faculty f ON f.id=e.faculty_id JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=t.id
                JOIN room r ON r.id=e.room_id WHERE e.year_timetable_id=? AND t.department_id=?
                ORDER BY d.id,e.day_no,e.period_no
                """, (row, index) -> new TimetableEntryDto(row.getLong("id"), year, row.getLong("division_id"),
                row.getString("division_code"), row.getInt("strength"), row.getLong("subject_id"), row.getString("subject_code"),
                SubjectTypeDto.valueOf(row.getString("subject_type")), row.getLong("faculty_id"), row.getString("faculty_code"),
                row.getInt("max_weekly_hours"), row.getLong("room_id"), row.getString("room_code"),
                RoomTypeDto.valueOf(row.getString("room_type")), row.getInt("capacity"), row.getInt("day_no"), row.getInt("period_no"),RoomTypeDto.valueOf(row.getString("required_room_type")),row.getInt("required_consecutive_periods")), timetableId, departmentId);
    }

    private TimetableEntryDto entryDetails(long entryId, int year, long termId, long departmentId, TimetableEditRequest request) {
        return entryDetails(entryId, year, termId, departmentId, request, 0);
    }

    private TimetableEntryDto entryDetails(long entryId, int year, long termId, long departmentId, TimetableEditRequest request, int blockLength) {
        List<TimetableEntryDto> rows = jdbc.query("""
                SELECT d.id division_id,d.division_code,d.strength,s.id subject_id,s.subject_code,s.subject_type,COALESCE(s.required_room_type,IF(s.subject_type='LAB','LAB','CLASSROOM')) required_room_type,s.required_consecutive_periods,
                       f.id faculty_id,f.faculty_code,c.max_weekly_hours,r.id room_id,r.room_code,r.room_type,r.capacity
                FROM division d JOIN subject s ON s.department_id=d.department_id
                JOIN faculty f ON f.department_id=d.department_id JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                JOIN room r ON r.department_id=d.department_id
                WHERE d.id=? AND s.id=? AND f.id=? AND r.id=? AND d.department_id=? AND d.year_no=? AND s.year_no=?
                  AND d.active=TRUE AND s.active=TRUE AND f.active=TRUE AND r.active=TRUE
                """, (row,index)->new TimetableEntryDto(entryId,year,row.getLong("division_id"),row.getString("division_code"),
                row.getInt("strength"),row.getLong("subject_id"),row.getString("subject_code"),SubjectTypeDto.valueOf(row.getString("subject_type")),
                row.getLong("faculty_id"),row.getString("faculty_code"),row.getInt("max_weekly_hours"),row.getLong("room_id"),
                row.getString("room_code"),RoomTypeDto.valueOf(row.getString("room_type")),row.getInt("capacity"),request.dayNo(),request.periodNo(),RoomTypeDto.valueOf(row.getString("required_room_type")),blockLength>0?blockLength:row.getInt("required_consecutive_periods")),
                termId,request.divisionId(),request.subjectId(),request.facultyId(),request.roomId(),departmentId,year,year);
        if(rows.isEmpty()) throw new AllocationNotFoundException("An edited division, subject, faculty or room is inactive, invalid, or belongs to a different year.");
        return rows.getFirst();
    }

    private List<TimetableEntryDto> readVersionEntries(long versionId, long departmentId) {
        return jdbc.query("""
                SELECT e.id,e.division_id,d.division_code,d.strength,e.subject_id,s.subject_code,s.year_no,s.subject_type,COALESCE(s.required_room_type,IF(s.subject_type='LAB','LAB','CLASSROOM')) required_room_type,e.required_consecutive_periods,
                       e.faculty_id,f.faculty_code,c.max_weekly_hours,e.room_id,r.room_code,r.room_type,r.capacity,e.day_no,e.period_no
                FROM timetable_version_entry e JOIN timetable_version v ON v.id=e.timetable_version_id
                JOIN year_timetable y ON y.id=v.year_timetable_id JOIN semester_term t ON t.id=y.term_id
                JOIN division d ON d.id=e.division_id JOIN subject s ON s.id=e.subject_id JOIN faculty f ON f.id=e.faculty_id
                JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=t.id JOIN room r ON r.id=e.room_id
                WHERE v.id=? AND t.department_id=?
                """, (row, index) -> new TimetableEntryDto(row.getLong("id"), row.getInt("year_no"), row.getLong("division_id"),
                row.getString("division_code"), row.getInt("strength"), row.getLong("subject_id"), row.getString("subject_code"),
                SubjectTypeDto.valueOf(row.getString("subject_type")), row.getLong("faculty_id"), row.getString("faculty_code"),
                row.getInt("max_weekly_hours"), row.getLong("room_id"), row.getString("room_code"),
                RoomTypeDto.valueOf(row.getString("room_type")), row.getInt("capacity"), row.getInt("day_no"), row.getInt("period_no"),RoomTypeDto.valueOf(row.getString("required_room_type")),row.getInt("required_consecutive_periods")), versionId, departmentId);
    }

    private SourceVersion sourceVersion(long termId, int year) {
        List<SourceVersion> rows = jdbc.query("""
                SELECT v.id,v.fingerprint FROM year_timetable y JOIN timetable_version v
                ON v.year_timetable_id=y.id AND v.version_no=y.current_version_no
                WHERE y.term_id=? AND y.year_no=? AND y.status='SUBMITTED'
                """, (row, index) -> new SourceVersion(row.getLong(1), row.getString(2)), termId, year);
        if (rows.isEmpty()) throw new IllegalStateException("Year " + year + " must be submitted before the next year can be generated.");
        return rows.getFirst();
    }

    private void requirePriorYearsSubmitted(long termId, int year) {
        requireYear(year);
        for (int prior = 1; prior < year; prior++) sourceVersion(termId, prior);
    }

    private void lockPriorYears(long termId, int year) {
        jdbc.query("SELECT id FROM year_timetable WHERE term_id=? AND year_no<? ORDER BY year_no FOR UPDATE",
                (row,index)->row.getLong(1), termId, year);
    }

    private long ensureYear(long termId, int year) {
        jdbc.update("INSERT INTO year_timetable (term_id, year_no, status) VALUES (?, ?, 'NOT_STARTED') ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)", termId, year);
        return jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=?", Long.class, termId, year);
    }

    private Year getYear(long termId, int year) {
        ensureYear(termId, year);
        return jdbc.queryForObject("SELECT id,status,current_version_no,fingerprint FROM year_timetable WHERE term_id=? AND year_no=?",
                (row, index) -> new Year(row.getLong(1), row.getString(2), row.getInt(3), row.getString(4)), termId, year);
    }

    private Year lockYear(long termId, int year) {
        ensureYear(termId, year);
        return jdbc.queryForObject("SELECT id,status,current_version_no,fingerprint FROM year_timetable WHERE term_id=? AND year_no=? FOR UPDATE",
                (row, index) -> new Year(row.getLong(1), row.getString(2), row.getInt(3), row.getString(4)), termId, year);
    }

    private void ensureDepartment(long termId, long departmentId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE id=? AND department_id=?", Integer.class, termId, departmentId);
        if (count == null || count == 0) throw new AllocationNotFoundException("Term does not exist in this department.");
    }

    private void requireEditable(Year year) {
        if ("SUBMITTED".equals(year.status())) throw new IllegalStateException("A submitted year is locked. An HOD must reopen it before editing.");
        if ("REVALIDATION_REQUIRED".equals(year.status())) throw new IllegalStateException("Revalidate this reopened year before editing.");
    }

    /** A coordinator edit to a submitted year starts the same revalidation path as an HOD reopen. */
    private Year prepareCoordinatorEdit(long termId, int year, Year current, ApiPrincipal actor) {
        requirePriorYearsSubmitted(termId, year);
        if (!"SUBMITTED".equals(current.status())) return current;
        jdbc.update("UPDATE year_timetable SET status='REOPENED', row_version=row_version+1 WHERE id=?", current.id());
        jdbc.update("UPDATE year_timetable SET status='REVALIDATION_REQUIRED', row_version=row_version+1 WHERE term_id=? AND year_no>? AND status='SUBMITTED'", termId, year);
        jdbc.update("UPDATE master_timetable SET status='VALIDATION_FAILED', row_version=row_version+1 WHERE term_id=?", termId);
        audit(actor, "YEAR_REOPENED_BY_COORDINATOR", "YEAR_TIMETABLE", Long.toString(current.id()), year);
        return new Year(current.id(), "REOPENED", current.versionNo(), current.fingerprint());
    }

    private void requireValid(ValidationReport report) {
        if (!report.isValid()) throw new IllegalStateException("E3 validation blocked the change: " + report.violations().stream()
                .map(Violation::message).limit(8).reduce((a,b)->a + "; " + b).orElse("one or more validation rules failed"));
    }

    private void ensureNoEmptyAllocation(List<ConstraintSnapshot.AllocationInput> rows) {
        if (rows.isEmpty()) throw new IllegalStateException("HOD must configure division-subject weekly hours before generation.");
    }

    private void audit(ApiPrincipal actor, String action, String type, String id, int year) {
        jdbc.update("INSERT INTO audit_log (department_id, actor_user_id, action, entity_type, entity_id, detail) VALUES (?, ?, ?, ?, ?, JSON_OBJECT('yearNo', ?))",
                actor.departmentId(), actor.userId(), action, type, id, year);
    }

    private void auditTerm(ApiPrincipal actor, String action, long termId) {
        jdbc.update("INSERT INTO audit_log (department_id, actor_user_id, action, entity_type, entity_id, detail) VALUES (?, ?, ?, 'SEMESTER_TERM', ?, JSON_OBJECT('termId', ?))",
                actor.departmentId(), actor.userId(), action, Long.toString(termId), termId);
    }

    private static String fingerprint(List<TimetableEntryDto> entries) {
        String canonical = entries.stream().sorted(Comparator.comparingLong(TimetableEntryDto::divisionId)
                .thenComparingInt(TimetableEntryDto::dayNo).thenComparingInt(TimetableEntryDto::periodNo))
                .map(e -> e.divisionId()+":"+e.subjectId()+":"+e.facultyId()+":"+e.roomId()+":"+e.dayNo()+":"+e.periodNo()+":"+e.requiredConsecutivePeriods())
                .reduce((a,b)->a+"\n"+b).orElse("");
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception impossible) { throw new IllegalStateException("SHA-256 is required.", impossible); }
    }

    private static void requireYear(int year) { if (year < 1 || year > 4) throw new IllegalArgumentException("Year must be between 1 and 4."); }
    private record Config(int days, int periods, int timeout, Double varianceTarget) { }
    private record EntryBlock(long divisionId,long subjectId,int dayNo,int periodNo,int requiredConsecutivePeriods) { }
    private record BlockPeriod(int periodNo,int requiredConsecutivePeriods) { }
    private record SourceVersion(long versionId, String fingerprint) { }
    private record Year(long id, String status, int versionNo, String fingerprint) { }
}
