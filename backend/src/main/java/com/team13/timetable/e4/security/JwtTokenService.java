package com.team13.timetable.e4.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtTokenService {
    private final SecretKey key;

    public JwtTokenService(@Value("${security.jwt-secret}") String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 UTF-8 bytes.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String issue(ApiPrincipal principal, long lifetimeSeconds) {
        Instant now = Instant.now();
        return Jwts.builder().subject(Long.toString(principal.userId()))
                .claim("departmentId", principal.departmentId()).claim("username", principal.username())
                .claim("role", principal.role()).claim("subtype", principal.coordinatorSubtype())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(lifetimeSeconds)))
                .signWith(key).compact();
    }

    public ApiPrincipal read(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return new ApiPrincipal(Long.parseLong(claims.getSubject()), claims.get("departmentId", Long.class),
                claims.get("username", String.class), claims.get("role", String.class),
                claims.get("subtype", String.class));
    }
}
