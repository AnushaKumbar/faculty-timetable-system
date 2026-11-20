package com.team13.timetable.e3.rules;

import com.team13.timetable.e3.domain.Timetable;
import com.team13.timetable.e3.domain.Violation;

import java.util.List;

public interface ValidationRule {
    List<Violation> validate(Timetable timetable);

    default String ruleId() {
        return getClass().getSimpleName();
    }
}
