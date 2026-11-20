package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.LoginRequest;
import com.team13.timetable.common.dto.LoginResponse;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.AuthenticationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationService authenticationService;
    public AuthController(AuthenticationService authenticationService) { this.authenticationService = authenticationService; }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) { return authenticationService.login(request); }

    @GetMapping("/me")
    public ApiPrincipal currentUser(@AuthenticationPrincipal ApiPrincipal principal) { return principal; }
}
