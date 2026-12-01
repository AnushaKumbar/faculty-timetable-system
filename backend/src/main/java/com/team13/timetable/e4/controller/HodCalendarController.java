package com.team13.timetable.e4.controller;

import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.HodCalendarService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

import java.time.LocalTime;

@RestController
@RequestMapping("/api/hod/terms/{termId}/calendar")
@PreAuthorize("hasRole('ADMIN_HOD')")
public class HodCalendarController {
    private final HodCalendarService calendars;

    public HodCalendarController(HodCalendarService calendars) { this.calendars=calendars; }

    @GetMapping
    public HodCalendarService.CalendarResponse read(@PathVariable long termId,@AuthenticationPrincipal ApiPrincipal actor) {
        return calendars.read(termId,actor);
    }

    @PutMapping
    public HodCalendarService.CalendarResponse update(@PathVariable long termId,@Valid @RequestBody CalendarUpdateRequest request,
                                                       @AuthenticationPrincipal ApiPrincipal actor) {
        return calendars.update(termId,actor,new HodCalendarService.CalendarUpdate(request.workingDaysPerWeek(),request.periodsPerDay(),request.generationTimeoutSeconds()));
    }

    @PostMapping("/breaks")
    public HodCalendarService.CalendarResponse addBreak(@PathVariable long termId,@Valid @RequestBody BreakRequest request,
                                                        @AuthenticationPrincipal ApiPrincipal actor) {
        return calendars.addNonTeachingPeriod(termId,actor,new HodCalendarService.NonTeachingPeriodRequest(request.dayNo(),request.periodNo(),request.label()));
    }

    @DeleteMapping("/breaks/{dayNo}/{periodNo}")
    public HodCalendarService.CalendarResponse removeBreak(@PathVariable long termId,@PathVariable @Min(1) @Max(7) int dayNo,
                                                           @PathVariable @Min(1) @Max(255) int periodNo,
                                                           @AuthenticationPrincipal ApiPrincipal actor) {
        return calendars.removeNonTeachingPeriod(termId,dayNo,periodNo,actor);
    }

    @PutMapping("/period-times/{periodNo}")
    public HodCalendarService.CalendarResponse savePeriodTime(@PathVariable long termId,@PathVariable @Min(1) @Max(255) int periodNo,
                                                               @Valid @RequestBody PeriodTimeRequest request,
                                                               @AuthenticationPrincipal ApiPrincipal actor) {
        return calendars.savePeriodTime(termId,periodNo,request.startTime(),request.endTime(),actor);
    }

    public record CalendarUpdateRequest(@Min(1) @Max(7) int workingDaysPerWeek,@Min(1) @Max(255) int periodsPerDay,
                                        @Min(1) @Max(300) int generationTimeoutSeconds) { }
    public record BreakRequest(@Min(1) @Max(7) int dayNo,@Min(1) @Max(255) int periodNo,
                              @NotBlank @Size(max=80) String label) { }
    public record PeriodTimeRequest(@NotNull LocalTime startTime,@NotNull LocalTime endTime) { }
}
