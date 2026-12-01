package com.team13.timetable.e3.domain;

import java.util.Objects;

public final class Subject {
    private final long id;
    private final String code;
    private final int yearNo;
    private final SubjectKind kind;
    private final RoomKind requiredRoomKind;
    private final int requiredConsecutivePeriods;

    public Subject(long id, String code, int yearNo, SubjectKind kind) {
        this(id,code,yearNo,kind,kind==SubjectKind.LAB?RoomKind.LAB:RoomKind.CLASSROOM);
    }

    public Subject(long id,String code,int yearNo,SubjectKind kind,RoomKind requiredRoomKind) {
        this(id,code,yearNo,kind,requiredRoomKind,SessionBlockPolicy.requiredPeriods(kind));
    }

    public Subject(long id,String code,int yearNo,SubjectKind kind,RoomKind requiredRoomKind,int requiredConsecutivePeriods) {
        if (id <= 0 || code == null || code.isBlank() || yearNo < 1 || yearNo > 4) {
            throw new IllegalArgumentException("Subject needs valid identity and academic year.");
        }
        this.id = id;
        this.code = code;
        this.yearNo = yearNo;
        this.kind = Objects.requireNonNull(kind, "Subject type is required.");
        this.requiredRoomKind = Objects.requireNonNull(requiredRoomKind,"Required room type is required.");
        if (kind == SubjectKind.THEORY && requiredConsecutivePeriods != 1) {
            throw new IllegalArgumentException("Theory sessions must occupy one period.");
        }
        if (kind == SubjectKind.LAB && (requiredConsecutivePeriods < 2 || requiredConsecutivePeriods > 3)) {
            throw new IllegalArgumentException("Lab sessions must occupy two or three consecutive periods.");
        }
        this.requiredConsecutivePeriods=requiredConsecutivePeriods;
    }

    public long id() { return id; }
    public String code() { return code; }
    public int yearNo() { return yearNo; }
    public SubjectKind kind() { return kind; }
    public RoomKind requiredRoomKind() { return requiredRoomKind; }
    public int requiredConsecutivePeriods(){return requiredConsecutivePeriods;}
}
