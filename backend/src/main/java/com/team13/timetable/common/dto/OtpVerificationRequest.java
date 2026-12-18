package com.team13.timetable.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record OtpVerificationRequest(@Positive long challengeId, @NotBlank @Pattern(regexp="^[0-9]{6}$") String otp) { }
