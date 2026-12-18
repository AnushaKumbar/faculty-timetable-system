package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.LoginRequest;
import com.team13.timetable.common.dto.LoginResponse;
import com.team13.timetable.common.dto.FacultyRegistrationRequest;
import com.team13.timetable.common.dto.FacultyPasswordRequest;
import com.team13.timetable.common.dto.FacultyPasswordResetRequest;
import com.team13.timetable.common.dto.OtpVerificationRequest;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.AuthenticationService;
import com.team13.timetable.e4.service.FacultyAccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationService authenticationService;
    private final FacultyAccountService facultyAccounts;
    public AuthController(AuthenticationService authenticationService, FacultyAccountService facultyAccounts) {
        this.authenticationService = authenticationService;
        this.facultyAccounts = facultyAccounts;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) { return authenticationService.login(request); }

    @PostMapping("/faculty/register")
    public Map<String, Object> register(@Valid @RequestBody FacultyRegistrationRequest request) {
        return facultyAccounts.register(request);
    }

    @PostMapping("/faculty/resend-otp")
    public Map<String, Object> resend(@Valid @RequestBody ChallengeId request) {
        return facultyAccounts.resend(request.challengeId());
    }

    @PostMapping("/faculty/verify-otp")
    public Map<String, Object> verify(@Valid @RequestBody OtpVerificationRequest request) {
        return facultyAccounts.verify(request);
    }

    @PostMapping("/faculty/password")
    public Map<String, Object> password(@Valid @RequestBody FacultyPasswordRequest request) {
        return facultyAccounts.createPassword(request);
    }

    @PostMapping("/faculty/forgot-password")
    public Map<String, Object> forgotPassword(@Valid @RequestBody FacultyPasswordResetRequest request) {
        return facultyAccounts.startPasswordReset(request);
    }

    @GetMapping("/faculty/approvals")
    @PreAuthorize("hasRole('ADMIN_HOD')")
    public List<Map<String, Object>> approvals(@AuthenticationPrincipal ApiPrincipal principal) {
        return facultyAccounts.pendingApprovals(principal);
    }

    @PostMapping("/faculty/approvals/{challengeId}/decision")
    @PreAuthorize("hasRole('ADMIN_HOD')")
    public void decide(@AuthenticationPrincipal ApiPrincipal principal, @PathVariable long challengeId,
                       @Valid @RequestBody AccountDecision request) {
        facultyAccounts.decide(principal, challengeId, request.approve(), request.reason());
    }

    public record ChallengeId(@Positive long challengeId) { }
    public record AccountDecision(boolean approve, @Size(max=500) String reason) { }

    @GetMapping("/me")
    public ApiPrincipal currentUser(@AuthenticationPrincipal ApiPrincipal principal) { return principal; }
}
