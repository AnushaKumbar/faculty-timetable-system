package com.team13.timetable.common.dto;

import com.team13.timetable.e4.security.ApiPrincipal;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, ApiPrincipal user) {
}
