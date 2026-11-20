package com.team13.timetable.common.dto;

import java.util.UUID;

public record GenerationRunResponse(UUID runId, GenerationResult result) { }
