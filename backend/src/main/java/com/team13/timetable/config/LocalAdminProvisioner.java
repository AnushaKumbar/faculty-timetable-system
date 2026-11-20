package com.team13.timetable.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/** Local-only bootstrap, enabled only when a password is supplied by ignored configuration. */
@Component
@Profile("!test")
@Order(1)
public class LocalAdminProvisioner implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String username;
    private final String departmentCode;
    private final String password;

    public LocalAdminProvisioner(JdbcTemplate jdbc, PasswordEncoder passwords,
                                 @Value("${local.bootstrap-admin-username:admin}") String username,
                                 @Value("${local.bootstrap-department-code:CSE}") String departmentCode,
                                 @Value("${local.bootstrap-admin-password:}") String password) {
        this.jdbc=jdbc; this.passwords=passwords; this.username=username; this.departmentCode=departmentCode; this.password=password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password == null || password.isBlank()) return;
        List<Long> departments = jdbc.query("SELECT id FROM department WHERE department_code=?", (row,index)->row.getLong(1), departmentCode);
        long departmentId;
        if (departments.isEmpty()) {
            jdbc.update("INSERT INTO department (department_code, name) VALUES (?, ?)", departmentCode, "Computer Science and Engineering");
            departmentId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        } else departmentId = departments.getFirst();
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE department_id=? AND username=?", Integer.class, departmentId, username);
        if (existing == null || existing == 0) {
            jdbc.update("INSERT INTO app_user (department_id, username, password_hash, user_role) VALUES (?, ?, ?, 'ADMIN_HOD')",
                    departmentId, username, passwords.encode(password));
        }
    }
}
