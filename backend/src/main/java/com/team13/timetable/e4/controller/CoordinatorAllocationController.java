package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.AllocationViewDto;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e1.service.AllocationVersionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CoordinatorAllocationController {
    private final AllocationVersionService allocations;
    public CoordinatorAllocationController(AllocationVersionService allocations) { this.allocations = allocations; }

    @GetMapping("/api/years/{year}/allocations")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public AllocationViewDto get(@PathVariable int year, @RequestParam long termId) {
        return allocations.latestApproved(termId, year).map(AllocationViewDto::from)
                .orElseThrow(() -> new AllocationNotFoundException("No approved allocation exists for this year."));
    }
}
