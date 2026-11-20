package com.team13.timetable.e3.domain;

public final class Section {
    private final long id;
    private final int yearNo;
    private final String code;
    private final int strength;

    public Section(long id, int yearNo, String code, int strength) {
        if (id <= 0 || yearNo < 1 || yearNo > 4 || code == null || code.isBlank() || strength <= 0) {
            throw new IllegalArgumentException("Section needs valid identity, academic year and strength.");
        }
        this.id = id;
        this.yearNo = yearNo;
        this.code = code;
        this.strength = strength;
    }

    public long id() { return id; }
    public int yearNo() { return yearNo; }
    public String code() { return code; }
    public int strength() { return strength; }
}
