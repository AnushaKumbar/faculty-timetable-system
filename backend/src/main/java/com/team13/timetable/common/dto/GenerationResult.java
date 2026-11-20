package com.team13.timetable.common.dto;

import java.util.List;

public record GenerationResult(
        Outcome outcome,
        List<TimetableEntryDto> entries,
        long allocationVersionId,
        String allocationFingerprint,
        List<ConstraintSnapshot.SourceYearInput> sourceYears,
        double score,
        int preferenceMatches,
        double workloadVariance,
        int relaxationTier,
        List<String> relaxations,
        long nodesExplored,
        long backtracks,
        long elapsedMillis,
        List<String> blockingConstraints) {

    public GenerationResult {
        entries = List.copyOf(entries);
        sourceYears = List.copyOf(sourceYears);
        relaxations = List.copyOf(relaxations);
        blockingConstraints = List.copyOf(blockingConstraints);
        if (outcome == null || allocationVersionId <= 0 || allocationFingerprint == null
                || preferenceMatches < 0 || relaxationTier < 0 || nodesExplored < 0 || backtracks < 0 || elapsedMillis < 0) {
            throw new IllegalArgumentException("Generation result metadata is invalid.");
        }
    }

    public enum Outcome {
        FEASIBLE,
        UNSATISFIABLE,
        TIMED_OUT,
        STALE,
        FAILED
    }
}
