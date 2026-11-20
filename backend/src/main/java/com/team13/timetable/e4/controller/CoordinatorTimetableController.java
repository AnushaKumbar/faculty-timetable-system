package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.*;
import com.team13.timetable.e3.domain.ValidationReport;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.CoordinatorTimetableService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/years/{year}")
public class CoordinatorTimetableController {
    private final CoordinatorTimetableService timetables;
    public CoordinatorTimetableController(CoordinatorTimetableService timetables) { this.timetables = timetables; }

    @PostMapping("/generate")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public GenerationRunResponse generate(@PathVariable int year, @RequestParam long termId,
                                          @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.generate(termId, year, actor, java.util.UUID.randomUUID());
    }

    @GetMapping("/entries")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public List<TimetableEntryDto> entries(@PathVariable int year, @RequestParam long termId,
                                           @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.entries(termId, year, actor.departmentId());
    }

    @PutMapping("/entries/{entryId}")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public TimetableEntryDto edit(@PathVariable int year, @RequestParam long termId, @PathVariable long entryId,
                                  @Valid @RequestBody TimetableEditRequest request,
                                  @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.edit(termId, year, entryId, actor.departmentId(), request, actor);
    }

    @PostMapping("/validate")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public ValidationResponseDto validate(@PathVariable int year, @RequestParam long termId,
                                          @AuthenticationPrincipal ApiPrincipal actor) {
        return ValidationResponseDto.from(timetables.validateYear(termId, year, actor.departmentId()));
    }

    @PostMapping("/submit")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public YearStatusDto submit(@PathVariable int year, @RequestParam long termId,
                                @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.submit(termId, year, actor.departmentId(), actor);
    }

    @GetMapping("/status")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public YearStatusDto status(@PathVariable int year, @RequestParam long termId,
                                @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.status(termId, year, actor.departmentId());
    }
}
