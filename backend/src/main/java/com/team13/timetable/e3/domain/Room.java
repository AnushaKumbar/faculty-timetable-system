package com.team13.timetable.e3.domain;

import java.util.Objects;

public final class Room {
    private final long id;
    private final String code;
    private final RoomKind kind;
    private final int capacity;

    public Room(long id, String code, RoomKind kind, int capacity) {
        if (id <= 0 || code == null || code.isBlank() || capacity <= 0) {
            throw new IllegalArgumentException("Room needs a positive id, code and capacity.");
        }
        this.id = id;
        this.code = code;
        this.kind = Objects.requireNonNull(kind, "Room type is required.");
        this.capacity = capacity;
    }

    public long id() { return id; }
    public String code() { return code; }
    public RoomKind kind() { return kind; }
    public int capacity() { return capacity; }
}
