package com.team13.timetable.e3.exception;

import java.util.List;

public final class PublishBlockedException extends RuntimeException {
    private final List<String> reasons;

    public PublishBlockedException(List<String> reasons) {
        super(String.join(" ", reasons));
        if (reasons == null || reasons.isEmpty()) {
            throw new IllegalArgumentException("A blocked publication must include at least one reason.");
        }
        this.reasons = List.copyOf(reasons);
    }

    public List<String> reasons() {
        return reasons;
    }
}
