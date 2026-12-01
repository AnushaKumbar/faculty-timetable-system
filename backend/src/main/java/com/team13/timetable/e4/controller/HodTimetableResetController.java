package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.TimetableResetResponse;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.CoordinatorTimetableService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod/terms/{termId}/timetables")
@PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
public class HodTimetableResetController {
    private final CoordinatorTimetableService timetables;

    public HodTimetableResetController(CoordinatorTimetableService timetables) {
        this.timetables = timetables;
    }

    @PostMapping("/reset")
    public TimetableResetResponse reset(@PathVariable long termId,
                                        @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.resetForManualAssignment(termId, actor);
    }
}
