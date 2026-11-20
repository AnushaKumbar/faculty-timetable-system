package com.team13.timetable.common.dto;

import java.time.Instant;
import java.util.Map;

public record ApiError(Instant timestamp, int status, String code, String message, Map<String, String> fields) {
    public ApiError { fields = Map.copyOf(fields); }
}
