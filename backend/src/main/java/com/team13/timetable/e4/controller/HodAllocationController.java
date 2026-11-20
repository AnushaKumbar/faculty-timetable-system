package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.AllocationMutationRequest;
import com.team13.timetable.common.dto.AllocationViewDto;
import com.team13.timetable.e1.model.AllocationItem;
import com.team13.timetable.e1.model.AllocationSnapshot;
import com.team13.timetable.e1.service.AllocationVersionService;
import com.team13.timetable.e4.security.ApiPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod/terms/{termId}/years/{year}/allocations")
@PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
public class HodAllocationController {
    private final AllocationVersionService allocations;
    public HodAllocationController(AllocationVersionService allocations) { this.allocations = allocations; }

    @GetMapping
    public AllocationViewDto get(@PathVariable long termId, @PathVariable int year) {
        return allocations.latestApproved(termId, year).map(AllocationViewDto::from)
                .orElseThrow(() -> new com.team13.timetable.e1.exception.AllocationNotFoundException("No approved allocation exists for this year."));
    }

    @PostMapping
    public AllocationViewDto add(@PathVariable long termId, @PathVariable int year,
                                 @Valid @RequestBody AllocationMutationRequest request,
                                 @AuthenticationPrincipal ApiPrincipal actor) {
        AllocationSnapshot saved = allocations.addAssignment(termId, year, actor.userId(),
                new AllocationItem(request.divisionId(), request.subjectId(), request.weeklyHours()));
        return AllocationViewDto.from(saved);
    }

    @PutMapping("/{divisionId}/{subjectId}")
    public AllocationViewDto update(@PathVariable long termId, @PathVariable int year,
                                    @PathVariable long divisionId, @PathVariable long subjectId,
                                    @Valid @RequestBody WeeklyHoursRequest request,
                                    @AuthenticationPrincipal ApiPrincipal actor) {
        AllocationSnapshot saved = allocations.updateWeeklyHours(termId, year, actor.userId(),
                divisionId, subjectId, request.weeklyHours());
        return AllocationViewDto.from(saved);
    }

    @DeleteMapping("/{divisionId}/{subjectId}")
    public AllocationViewDto delete(@PathVariable long termId, @PathVariable int year,
                                    @PathVariable long divisionId, @PathVariable long subjectId,
                                    @AuthenticationPrincipal ApiPrincipal actor) {
        AllocationSnapshot saved = allocations.deleteAssignment(termId, year, actor.userId(), divisionId, subjectId);
        return AllocationViewDto.from(saved);
    }

    public record WeeklyHoursRequest(@jakarta.validation.constraints.Positive int weeklyHours) { }
}
