package com.team13.timetable.e3.domain;

import java.util.Objects;

public final class Subject {
    private final long id;
    private final String code;
    private final int yearNo;
    private final SubjectKind kind;

    public Subject(long id, String code, int yearNo, SubjectKind kind) {
        if (id <= 0 || code == null || code.isBlank() || yearNo < 1 || yearNo > 4) {
            throw new IllegalArgumentException("Subject needs valid identity and academic year.");
        }
        this.id = id;
        this.code = code;
        this.yearNo = yearNo;
        this.kind = Objects.requireNonNull(kind, "Subject type is required.");
    }

    public long id() { return id; }
    public String code() { return code; }
    public int yearNo() { return yearNo; }
    public SubjectKind kind() { return kind; }
}
