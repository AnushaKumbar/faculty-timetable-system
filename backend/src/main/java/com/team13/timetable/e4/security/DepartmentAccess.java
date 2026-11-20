package com.team13.timetable.e4.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("departmentAccess")
public class DepartmentAccess {
    private final JdbcTemplate jdbc;
    public DepartmentAccess(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public boolean owns(Authentication authentication, long termId) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiPrincipal principal)) return false;
        List<Long> rows = jdbc.query("SELECT id FROM semester_term WHERE id = ? AND department_id = ?",
                (rs, index) -> rs.getLong(1), termId, principal.departmentId());
        return !rows.isEmpty();
    }
}
