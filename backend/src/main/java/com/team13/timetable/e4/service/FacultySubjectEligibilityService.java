package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.FacultySubjectEligibilityDto;
import com.team13.timetable.common.dto.FacultySubjectEligibilityRequest;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Department-scoped faculty-to-subject permissions used by generation and validation. */
@Service
public class FacultySubjectEligibilityService {
    private final JdbcTemplate jdbc;
    private final TermScheduleInvalidationService scheduleInvalidation;

    public FacultySubjectEligibilityService(JdbcTemplate jdbc, TermScheduleInvalidationService scheduleInvalidation) {
        this.jdbc = jdbc;
        this.scheduleInvalidation = scheduleInvalidation;
    }

    public List<FacultySubjectEligibilityDto> list(long departmentId) {
        return jdbc.query("""
                SELECT f.id AS facultyId, f.faculty_code AS facultyCode, f.display_name AS facultyName,
                       f.specialization, f.active AS facultyActive, s.id AS subjectId,
                       s.subject_code AS subjectCode, s.name AS subjectName, s.year_no AS yearNo,
                       s.active AS subjectActive
                FROM faculty_subject_eligibility e
                JOIN faculty f ON f.id=e.faculty_id
                JOIN subject s ON s.id=e.subject_id
                WHERE f.department_id=? AND s.department_id=?
                ORDER BY s.year_no, s.subject_code, f.display_name
                """, (row, index) -> new FacultySubjectEligibilityDto(
                row.getLong("facultyId"), row.getString("facultyCode"), row.getString("facultyName"),
                row.getString("specialization"), row.getBoolean("facultyActive"), row.getLong("subjectId"),
                row.getString("subjectCode"), row.getString("subjectName"), row.getInt("yearNo"),
                row.getBoolean("subjectActive")), departmentId, departmentId);
    }

    @Transactional
    public FacultySubjectEligibilityDto add(long departmentId, FacultySubjectEligibilityRequest request, ApiPrincipal actor) {
        List<FacultySubjectEligibilityDto> targets = jdbc.query("""
                SELECT f.id AS facultyId, f.faculty_code AS facultyCode, f.display_name AS facultyName,
                       f.specialization, f.active AS facultyActive, s.id AS subjectId,
                       s.subject_code AS subjectCode, s.name AS subjectName, s.year_no AS yearNo,
                       s.active AS subjectActive
                FROM faculty f JOIN subject s ON s.department_id=f.department_id
                WHERE f.id=? AND s.id=? AND f.department_id=? AND f.active=TRUE AND s.active=TRUE
                FOR UPDATE
                """, (row, index) -> new FacultySubjectEligibilityDto(
                row.getLong("facultyId"), row.getString("facultyCode"), row.getString("facultyName"),
                row.getString("specialization"), row.getBoolean("facultyActive"), row.getLong("subjectId"),
                row.getString("subjectCode"), row.getString("subjectName"), row.getInt("yearNo"),
                row.getBoolean("subjectActive")), request.facultyId(), request.subjectId(), departmentId);
        if (targets.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Choose an active faculty member and subject from this department.");

        try {
            jdbc.update("INSERT INTO faculty_subject_eligibility(faculty_id, subject_id) VALUES (?, ?)",
                    request.facultyId(), request.subjectId());
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This faculty member is already linked to that subject.");
        }

        invalidateDepartmentSchedules(departmentId);
        audit(actor, "FACULTY_SUBJECT_ELIGIBILITY_ADDED", request.facultyId() + ":" + request.subjectId());
        return targets.getFirst();
    }

    @Transactional
    public void remove(long departmentId, long facultyId, long subjectId, ApiPrincipal actor) {
        int removed = jdbc.update("""
                DELETE e FROM faculty_subject_eligibility e
                JOIN faculty f ON f.id=e.faculty_id
                JOIN subject s ON s.id=e.subject_id
                WHERE e.faculty_id=? AND e.subject_id=? AND f.department_id=? AND s.department_id=?
                """, facultyId, subjectId, departmentId, departmentId);
        if (removed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty-subject link was not found.");
        invalidateDepartmentSchedules(departmentId);
        audit(actor, "FACULTY_SUBJECT_ELIGIBILITY_REMOVED", facultyId + ":" + subjectId);
    }

    private void invalidateDepartmentSchedules(long departmentId) {
        scheduleInvalidation.invalidateForDepartmentConstraintChange(departmentId);
    }

    private void audit(ApiPrincipal actor, String action, String pair) {
        jdbc.update("""
                INSERT INTO audit_log (department_id,actor_user_id,action,entity_type,entity_id,detail)
                VALUES (?, ?, ?, 'FACULTY_SUBJECT_ELIGIBILITY', ?, JSON_OBJECT('facultyId', ?, 'subjectId', ?))
                """, actor.departmentId(), actor.userId(), action, pair,
                pair.substring(0, pair.indexOf(':')), pair.substring(pair.indexOf(':') + 1));
    }
}
