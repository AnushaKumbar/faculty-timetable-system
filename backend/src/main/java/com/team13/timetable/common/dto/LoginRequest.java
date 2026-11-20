package com.team13.timetable.common.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String departmentCode, @NotBlank String username, @NotBlank String password) {
}
