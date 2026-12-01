package com.team13.timetable.e3.domain;

/** Theory uses one period; labs default to three periods unless a subject configures another block length. */
public final class SessionBlockPolicy {
    private SessionBlockPolicy() { }

    public static int requiredPeriods(SubjectKind kind) {
        return kind == SubjectKind.LAB ? 3 : 1;
    }

    public static boolean consecutiveSessionsConflict(SubjectKind kind, int firstDay, int firstStart, int firstLength,
                                                     int secondDay, int secondStart, int secondLength) {
        if (kind != SubjectKind.THEORY || firstDay != secondDay) return false;
        int firstEnd = firstStart + firstLength - 1;
        int secondEnd = secondStart + secondLength - 1;
        return firstEnd + 1 == secondStart || secondEnd + 1 == firstStart;
    }
}
