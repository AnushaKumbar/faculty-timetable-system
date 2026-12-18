package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.LoginRequest;
import com.team13.timetable.common.dto.LoginResponse;
import com.team13.timetable.e4.exception.ApiAuthenticationException;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.security.JwtTokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthenticationService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;
    private final long tokenLifetimeSeconds;
    private final String dummyHash;

    public AuthenticationService(JdbcTemplate jdbc, PasswordEncoder passwords, JwtTokenService tokens,
                                 @Value("${security.jwt-lifetime-seconds:3600}") long tokenLifetimeSeconds) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.tokens = tokens;
        this.tokenLifetimeSeconds = tokenLifetimeSeconds;
        this.dummyHash = passwords.encode("constant-time-dummy-password");
    }

    @Transactional(noRollbackFor = ApiAuthenticationException.class)
    public LoginResponse login(LoginRequest request) {
        List<Account> accounts = jdbc.query("""
                SELECT u.id, u.department_id, u.username, u.password_hash, u.user_role,
                       u.coordinator_subtype, u.failed_login_count, u.locked, u.enabled, u.account_status
                FROM app_user u JOIN department d ON d.id = u.department_id
                WHERE d.department_code = ? AND (LOWER(u.username) = LOWER(?) OR LOWER(u.email) = LOWER(?)) FOR UPDATE
                """, (row, index) -> new Account(row.getLong("id"), row.getLong("department_id"),
                row.getString("username"), row.getString("password_hash"), row.getString("user_role"),
                row.getString("coordinator_subtype"), row.getInt("failed_login_count"),
                row.getBoolean("locked"), row.getBoolean("enabled"), row.getString("account_status")), request.departmentCode(), request.username(), request.username());
        if (accounts.isEmpty() || accounts.size() > 1) {
            passwords.matches(request.password(), dummyHash);
            throw new ApiAuthenticationException("Invalid department, username or password.");
        }
        Account account = accounts.getFirst();
        if (account.locked() || !account.enabled() || !"ACTIVE".equals(account.status())) throw new ApiAuthenticationException("Account is locked, disabled or awaiting approval.");
        if (!passwords.matches(request.password(), account.passwordHash())) {
            int failed = Math.min(5, account.failedLoginCount() + 1);
            jdbc.update("UPDATE app_user SET failed_login_count = ?, locked = ? WHERE id = ?",
                    failed, failed >= 5, account.id());
            throw new ApiAuthenticationException("Invalid department, username or password.");
        }
        jdbc.update("UPDATE app_user SET failed_login_count = 0, last_login_at = CURRENT_TIMESTAMP(6) WHERE id = ?", account.id());
        ApiPrincipal principal = new ApiPrincipal(account.id(), account.departmentId(), account.username(),
                account.role(), account.subtype());
        return new LoginResponse(tokens.issue(principal, tokenLifetimeSeconds), "Bearer", tokenLifetimeSeconds, principal);
    }

    private record Account(long id, long departmentId, String username, String passwordHash, String role,
                           String subtype, int failedLoginCount, boolean locked, boolean enabled, String status) { }
}
