package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.FacultyWorkloadUpdateResponse;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** HOD-owned weekly workload limits for active faculty in a term. */
@Service
public class FacultyWorkloadService {
    private final JdbcTemplate jdbc;
    private final TermScheduleInvalidationService scheduleInvalidation;

    public FacultyWorkloadService(JdbcTemplate jdbc, TermScheduleInvalidationService scheduleInvalidation) {
        this.jdbc = jdbc;
        this.scheduleInvalidation = scheduleInvalidation;
    }

    @Transactional
    public FacultyWorkloadUpdateResponse update(long termId, long facultyId, int maximumWeeklyPeriods, ApiPrincipal actor) {
        Integer ownedTerm = jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE id=? AND department_id=?",
                Integer.class, termId, actor.departmentId());
        if (ownedTerm == null || ownedTerm == 0) throw new AllocationNotFoundException("Term does not exist in this department.");

        List<Long> facultyRows = jdbc.query("SELECT id FROM faculty WHERE id=? AND department_id=? AND active=TRUE FOR UPDATE",
                (row, index) -> row.getLong(1), facultyId, actor.departmentId());
        if (facultyRows.isEmpty()) throw new AllocationNotFoundException("Active faculty member does not exist in this department.");
        List<Integer> currentLimits = jdbc.query("SELECT max_weekly_hours FROM faculty_term_config WHERE faculty_id=? AND term_id=? FOR UPDATE",
                (row, index) -> row.getInt(1), facultyId, termId);
        Integer previousLimit = currentLimits.isEmpty() ? null : currentLimits.getFirst();
        if (previousLimit != null && previousLimit == maximumWeeklyPeriods) {
            return new FacultyWorkloadUpdateResponse(facultyId, maximumWeeklyPeriods, 0);
        }

        jdbc.update("""
                INSERT INTO faculty_term_config (faculty_id,term_id,max_weekly_hours) VALUES (?,?,?)
                ON DUPLICATE KEY UPDATE max_weekly_hours=VALUES(max_weekly_hours)
                """, facultyId, termId, maximumWeeklyPeriods);
        int revalidationCount = scheduleInvalidation.invalidateForConstraintChange(termId);
        jdbc.update("""
                INSERT INTO audit_log (department_id,actor_user_id,action,entity_type,entity_id,detail)
                VALUES (?,?,?,'FACULTY_TERM_CONFIG',?,JSON_OBJECT('termId',?,'oldMaximumWeeklyPeriods',?,'newMaximumWeeklyPeriods',?))
                """, actor.departmentId(), actor.userId(), "FACULTY_WORKLOAD_UPDATED", Long.toString(facultyId),
                termId, previousLimit, maximumWeeklyPeriods);
        return new FacultyWorkloadUpdateResponse(facultyId, maximumWeeklyPeriods, revalidationCount);
    }
}
