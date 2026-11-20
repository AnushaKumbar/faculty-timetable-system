package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.YearStatusDto;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.CoordinatorTimetableService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/hod/terms/{termId}/years/{year}")
@PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
public class HodWorkflowController {
    private final CoordinatorTimetableService timetables;
    public HodWorkflowController(CoordinatorTimetableService timetables) { this.timetables = timetables; }

    @PostMapping("/reopen")
    public YearStatusDto reopen(@PathVariable long termId, @PathVariable int year,
                                @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.reopen(termId, year, actor);
    }
}
