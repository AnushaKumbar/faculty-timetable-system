package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.FacultyWorkloadUpdateRequest;
import com.team13.timetable.common.dto.FacultyWorkloadUpdateResponse;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.FacultyWorkloadService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod/terms/{termId}/faculty-workloads")
@PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
public class HodFacultyWorkloadController {
    private final FacultyWorkloadService workloads;

    public HodFacultyWorkloadController(FacultyWorkloadService workloads) { this.workloads = workloads; }

    @PutMapping("/{facultyId}")
    public FacultyWorkloadUpdateResponse update(@PathVariable long termId, @PathVariable long facultyId,
                                                @Valid @RequestBody FacultyWorkloadUpdateRequest request,
                                                @AuthenticationPrincipal ApiPrincipal actor) {
        return workloads.update(termId, facultyId, request.maximumWeeklyPeriods(), actor);
    }
}
