package com.team13.timetable.e4.security;

public record ApiPrincipal(long userId, long departmentId, String username, String role, String coordinatorSubtype) {
}
