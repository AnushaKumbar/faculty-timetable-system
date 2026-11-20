package com.team13.timetable.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ApprovalRequest(@NotBlank @Size(max=2000) String decision, @Size(max=2000) String remarks,
                              @NotNull List<@jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(4) Integer> reopenYears) { }
