package com.team13.timetable.e4.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("yearAccess")
public class YearAccess {
    public boolean canAccess(Authentication authentication, int year) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiPrincipal principal)) return false;
        if (year < 1 || year > 4) return false;
        return switch (principal.role()) {
            case "ADMIN_HOD" -> true;
            case "COORDINATOR" -> "FIRST_YEAR".equals(principal.coordinatorSubtype()) ? year == 1 : year >= 2;
            default -> false;
        };
    }

    public boolean isCoordinatorFor(Authentication authentication, int year) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiPrincipal principal)
                || !"COORDINATOR".equals(principal.role())) return false;
        return "FIRST_YEAR".equals(principal.coordinatorSubtype()) ? year == 1 : year >= 2 && year <= 4;
    }
}
