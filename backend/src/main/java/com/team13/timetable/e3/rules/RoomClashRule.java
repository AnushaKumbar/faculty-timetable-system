package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.TimetableEntry;

public final class RoomClashRule extends ClashRule {
    @Override
    protected ResourceKey resourceKey(TimetableEntry entry) {
        return new ResourceKey("ROOM", entry.room().id());
    }
}
