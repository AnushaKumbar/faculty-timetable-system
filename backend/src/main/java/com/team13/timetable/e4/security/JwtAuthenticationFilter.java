package com.team13.timetable.e4.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.JdbcTemplate;
import io.jsonwebtoken.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService tokens;
    private final JdbcTemplate jdbc;

    public JwtAuthenticationFilter(JwtTokenService tokens, JdbcTemplate jdbc) { this.tokens = tokens; this.jdbc = jdbc; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            ApiPrincipal tokenPrincipal;
            try {
                tokenPrincipal = tokens.read(header.substring(7));
            } catch (JwtException | IllegalArgumentException invalidToken) {
                SecurityContextHolder.clearContext();
                chain.doFilter(request, response);
                return;
            }
            var currentUsers = jdbc.query("""
                    SELECT department_id, username, user_role, coordinator_subtype
                    FROM app_user WHERE id=? AND enabled=TRUE AND locked=FALSE AND account_status='ACTIVE'
                    """, (row, index) -> new ApiPrincipal(tokenPrincipal.userId(), row.getLong(1),
                    row.getString(2), row.getString(3), row.getString(4)), tokenPrincipal.userId());
            if (currentUsers.isEmpty()) {
                SecurityContextHolder.clearContext();
            } else {
                ApiPrincipal principal = currentUsers.getFirst();
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + principal.role())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        chain.doFilter(request, response);
    }
}
