package com.team13.timetable.e1.model;

import java.time.Instant;
import java.util.List;

public record AllocationSnapshot(
        long versionId,
        long termId,
        int yearNo,
        int versionNo,
        String fingerprint,
        Instant createdAt,
        List<AllocationItem> assignments) {

    public AllocationSnapshot {
        assignments = List.copyOf(assignments);
    }
}
