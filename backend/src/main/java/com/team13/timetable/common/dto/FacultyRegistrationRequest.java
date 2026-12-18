package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record FacultyRegistrationRequest(@NotBlank @Size(max=20) String departmentCode,
                                         @NotBlank @Size(max=140) String fullName,
                                         @NotBlank @Email @Size(max=254) @Pattern(regexp="(?i)^[A-Z0-9._%+-]+@kletech\\.ac\\.in$") String email,
                                         @NotBlank @Size(min=3,max=80) String username,
                                         @NotBlank @Size(max=30) String employeeId) { }
