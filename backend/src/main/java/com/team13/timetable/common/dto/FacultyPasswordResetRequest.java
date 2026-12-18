package com.team13.timetable.common.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record FacultyPasswordResetRequest(@NotBlank @Size(max=20) String departmentCode,
                                          @NotBlank @Email @Pattern(regexp="(?i)^[A-Z0-9._%+-]+@kletech\\.ac\\.in$") String email) { }
