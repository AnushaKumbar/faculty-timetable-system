package com.team13.timetable.e3.domain;

public record EligibilityPair(long facultyId, long subjectId) {
    public EligibilityPair {
        if (facultyId <= 0 || subjectId <= 0) {
            throw new IllegalArgumentException("Eligibility needs a faculty and subject.");
        }
    }
}
