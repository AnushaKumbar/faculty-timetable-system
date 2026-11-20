package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.ApprovalRequest;
import com.team13.timetable.common.dto.MasterStatusDto;
import com.team13.timetable.common.dto.ValidationResponseDto;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.MasterWorkflowService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/master/terms/{termId}")
public class MasterWorkflowController {
    private final MasterWorkflowService master;
    public MasterWorkflowController(MasterWorkflowService master) { this.master = master; }

    @PostMapping("/validate")
    @PreAuthorize("(hasRole('ADMIN_HOD') or (hasRole('COORDINATOR') and authentication.principal.coordinatorSubtype == 'ALL_YEAR')) and @departmentAccess.owns(authentication, #termId)")
    public ValidationResponseDto validate(@PathVariable long termId, @AuthenticationPrincipal ApiPrincipal actor) {
        return master.validate(termId, actor);
    }

    @PostMapping("/review")
    @PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
    public MasterStatusDto review(@PathVariable long termId, @Valid @RequestBody ApprovalRequest request,
                                  @AuthenticationPrincipal ApiPrincipal actor) {
        if (!"APPROVED".equals(request.decision()) && !"REJECTED".equals(request.decision())) {
            throw new IllegalArgumentException("Decision must be APPROVED or REJECTED.");
        }
        if (request.remarks() == null || request.remarks().isBlank()) throw new IllegalArgumentException("HOD remarks are required.");
        return master.approve(termId, request.decision(), request.remarks(), request.reopenYears(), actor);
    }

    @PostMapping("/publish")
    @PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
    public MasterStatusDto publish(@PathVariable long termId, @AuthenticationPrincipal ApiPrincipal actor) {
        return master.publish(termId, actor);
    }

    @GetMapping("/status")
    @PreAuthorize("(hasRole('ADMIN_HOD') or hasRole('COORDINATOR')) and @departmentAccess.owns(authentication, #termId)")
    public MasterStatusDto status(@PathVariable long termId) { return master.status(termId); }
}
