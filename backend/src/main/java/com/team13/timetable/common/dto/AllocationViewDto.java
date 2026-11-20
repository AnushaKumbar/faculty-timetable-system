package com.team13.timetable.common.dto;

import com.team13.timetable.e1.model.AllocationSnapshot;
import java.time.Instant;
import java.util.List;

public record AllocationViewDto(long versionId, long termId, int yearNo, int versionNo, String fingerprint,
                                Instant createdAt, List<Assignment> assignments) {
    public AllocationViewDto { assignments = List.copyOf(assignments); }
    public static AllocationViewDto from(AllocationSnapshot snapshot) {
        return new AllocationViewDto(snapshot.versionId(), snapshot.termId(), snapshot.yearNo(), snapshot.versionNo(),
                snapshot.fingerprint(), snapshot.createdAt(), snapshot.assignments().stream()
                .map(item -> new Assignment(item.divisionId(), item.subjectId(), item.weeklyHours())).toList());
    }
    public record Assignment(long divisionId, long subjectId, int weeklyHours) { }
}
