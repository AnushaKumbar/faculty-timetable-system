package com.team13.timetable.e4.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Reopens submitted years and invalidates publication after a term constraint changes. */
@Service
public class TermScheduleInvalidationService {
    private final JdbcTemplate jdbc;

    public TermScheduleInvalidationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public int invalidateForConstraintChange(long termId) {
        int submittedYears = jdbc.update("UPDATE year_timetable SET status='REVALIDATION_REQUIRED',row_version=row_version+1 WHERE term_id=? AND status='SUBMITTED'", termId);
        jdbc.update("UPDATE master_timetable SET status='VALIDATION_FAILED',row_version=row_version+1 WHERE term_id=? AND status IN ('AWAITING_HOD_APPROVAL','APPROVED','PUBLISHED')", termId);
        return submittedYears;
    }

    public int invalidateForDepartmentConstraintChange(long departmentId) {
        int submittedYears = jdbc.update("""
                UPDATE year_timetable SET status='REVALIDATION_REQUIRED',row_version=row_version+1
                WHERE status='SUBMITTED' AND term_id IN (SELECT id FROM semester_term WHERE department_id=?)
                """, departmentId);
        jdbc.update("""
                UPDATE master_timetable SET status='VALIDATION_FAILED',row_version=row_version+1
                WHERE status IN ('AWAITING_HOD_APPROVAL','APPROVED','PUBLISHED')
                  AND term_id IN (SELECT id FROM semester_term WHERE department_id=?)
                """, departmentId);
        return submittedYears;
    }
}
