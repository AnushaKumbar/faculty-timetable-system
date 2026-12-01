package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.*;
import com.team13.timetable.e3.domain.ValidationReport;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.service.CoordinatorTimetableService;
import com.team13.timetable.e4.service.ResourceReportService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

@RestController
@RequestMapping("/api/years/{year}")
public class CoordinatorTimetableController {
    private final CoordinatorTimetableService timetables;
    private final JdbcTemplate jdbc;
    private final ResourceReportService resourceReports;
    public CoordinatorTimetableController(CoordinatorTimetableService timetables, JdbcTemplate jdbc, ResourceReportService resourceReports) { this.timetables = timetables; this.jdbc = jdbc; this.resourceReports=resourceReports; }

    @GetMapping("/resources")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public ResourceReportService.ResourceReport resourceReport(@PathVariable int year,@RequestParam long termId,
                                                               @AuthenticationPrincipal ApiPrincipal actor) {
        return resourceReports.read(termId,year,actor.departmentId());
    }

    @GetMapping("/assignment-options")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public AssignmentOptions assignmentOptions(@PathVariable int year, @RequestParam long termId,
                                               @RequestParam(required=false) Integer dayNo,
                                               @RequestParam(required=false) Integer periodNo,
                                               @RequestParam(required=false) Long excludeEntryId,
                                               @AuthenticationPrincipal ApiPrincipal actor) {
        var subjects = jdbc.query("""
                SELECT DISTINCT s.id,s.subject_code,s.name,s.subject_type,COALESCE(s.required_room_type,IF(s.subject_type='LAB','LAB','CLASSROOM')) required_room_type,s.required_consecutive_periods FROM academic_allocation_version v
                JOIN division_subject_allocation a ON a.allocation_version_id=v.id JOIN subject s ON s.id=a.subject_id
                WHERE v.term_id=? AND v.year_no=? AND v.version_status='APPROVED' AND v.current_marker=1 AND s.active=TRUE
                ORDER BY s.subject_code
                """, (rs,i)->new SubjectOption(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getInt(6)),termId,year);
        var divisions = jdbc.query("SELECT id,division_code FROM division WHERE department_id=? AND year_no=? AND active=TRUE ORDER BY division_code",
                (rs,i)->new IdLabel(rs.getLong(1),rs.getString(2)),actor.departmentId(),year);
        var faculty = jdbc.query("""
                SELECT DISTINCT f.id,f.faculty_code,f.display_name,c.max_weekly_hours,
                (SELECT COUNT(*) FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id
                 WHERE e.faculty_id=f.id AND y.term_id=? AND y.status IN ('IN_PROGRESS','SUBMITTED','REVALIDATION_REQUIRED')) assigned_periods,
                EXISTS(SELECT 1 FROM faculty_availability a WHERE a.faculty_id=f.id AND a.term_id=? AND a.day_no=? AND a.period_no=? AND a.availability_type='UNAVAILABLE') unavailable
                FROM faculty f
                JOIN faculty_subject_eligibility e ON e.faculty_id=f.id JOIN subject s ON s.id=e.subject_id
                JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                WHERE f.department_id=? AND f.active=TRUE AND s.year_no=? AND s.active=TRUE ORDER BY f.display_name
                """,(rs,i)->new FacultyOption(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getBoolean(6)),
                termId,termId,dayNo==null?0:dayNo,periodNo==null?0:periodNo,termId,actor.departmentId(),year);
        var rooms = jdbc.query("""
                SELECT r.id,r.room_code,r.room_type,
                (SELECT CONCAT('Year ',y.year_no,' · Division ',d.division_code,' · ',s.subject_code)
                 FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id
                 JOIN division d ON d.id=e.division_id JOIN subject s ON s.id=e.subject_id
                 WHERE e.room_id=r.id AND y.term_id=? AND e.day_no=? AND e.period_no=?
                   AND y.status IN ('IN_PROGRESS','SUBMITTED','REVALIDATION_REQUIRED') AND e.id<>?
                 ORDER BY y.year_no LIMIT 1) occupied_by
                FROM room r WHERE r.department_id=? AND r.active=TRUE ORDER BY r.room_code
                """,(rs,i)->new RoomOption(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4)),
                termId,dayNo==null?0:dayNo,periodNo==null?0:periodNo,excludeEntryId==null?0:excludeEntryId,actor.departmentId());
        var allocationPairs = jdbc.query("""
                SELECT DISTINCT division_id,subject_id FROM academic_allocation_version v
                JOIN division_subject_allocation a ON a.allocation_version_id=v.id
                WHERE v.term_id=? AND v.year_no=? AND v.version_status='APPROVED' AND v.current_marker=1
                """,(rs,i)->new AllocationPair(rs.getLong(1),rs.getLong(2)),termId,year);
        var eligibility = jdbc.query("""
                SELECT e.subject_id,e.faculty_id FROM faculty_subject_eligibility e JOIN faculty f ON f.id=e.faculty_id
                JOIN subject s ON s.id=e.subject_id WHERE f.department_id=? AND f.active=TRUE AND s.year_no=? AND s.active=TRUE
                """,(rs,i)->new EligibilityPair(rs.getLong(1),rs.getLong(2)),actor.departmentId(),year);
        return new AssignmentOptions(subjects,divisions,faculty,rooms,allocationPairs,eligibility);
    }

    @GetMapping("/divisions")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public List<IdLabel> divisions(@PathVariable int year, @RequestParam long termId,
                                   @AuthenticationPrincipal ApiPrincipal actor) {
        return jdbc.query("SELECT id,division_code FROM division WHERE department_id=? AND year_no=? AND active=TRUE ORDER BY division_code",
                (rs,i)->new IdLabel(rs.getLong(1),rs.getString(2)),actor.departmentId(),year);
    }

    @GetMapping("/grid-options")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public GridViewOptions gridOptions(@PathVariable int year, @RequestParam long termId,
                                       @AuthenticationPrincipal ApiPrincipal actor) {
        var divisions = jdbc.query("SELECT id,division_code,division_code FROM division WHERE department_id=? AND year_no=? AND active=TRUE ORDER BY division_code",
                (rs,i)->new ViewOption(rs.getLong(1),rs.getString(2),rs.getString(3)),actor.departmentId(),year);
        var faculty = jdbc.query("""
                SELECT f.id,f.faculty_code,f.display_name,c.max_weekly_hours,
                (SELECT COUNT(*) FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id
                 WHERE e.faculty_id=f.id AND y.term_id=? AND y.status IN ('IN_PROGRESS','SUBMITTED','REVALIDATION_REQUIRED')) assigned_periods,
                FALSE unavailable
                FROM faculty f JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                WHERE f.department_id=? AND f.active=TRUE ORDER BY f.display_name
                """,(rs,i)->new FacultyOption(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getInt(4),rs.getInt(5),rs.getBoolean(6)),
                termId,termId,actor.departmentId());
        var rooms = jdbc.query("SELECT id,room_code,room_code FROM room WHERE department_id=? AND active=TRUE ORDER BY room_code",
                (rs,i)->new ViewOption(rs.getLong(1),rs.getString(2),rs.getString(3)),actor.departmentId());
        var subjects = jdbc.query("SELECT id,subject_code,name,subject_type FROM subject WHERE department_id=? AND year_no=? AND active=TRUE ORDER BY subject_code",
                (rs,i)->new ViewSubject(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4)),actor.departmentId(),year);
        return new GridViewOptions(divisions,faculty,rooms,subjects);
    }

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
                                  @Valid @RequestBody TimetableAssignmentRequest request,
                                  @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.edit(termId, year, entryId, actor.departmentId(), request, actor);
    }

    @DeleteMapping("/entries/{entryId}")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public void clear(@PathVariable int year, @RequestParam long termId, @PathVariable long entryId,
                      @AuthenticationPrincipal ApiPrincipal actor) {
        timetables.clearEntry(termId, year, entryId, actor.departmentId(), actor);
    }

    @PostMapping("/entries")
    @PreAuthorize("@yearAccess.isCoordinatorFor(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public TimetableEntryDto assign(@PathVariable int year, @RequestParam long termId,
                                    @Valid @RequestBody TimetableAssignmentRequest request,
                                    @AuthenticationPrincipal ApiPrincipal actor) {
        return timetables.assign(termId, year, actor.departmentId(), request, actor);
    }

    @PostMapping("/validate")
    @PreAuthorize("@yearAccess.canAccess(authentication, #year) and @departmentAccess.owns(authentication, #termId)")
    public ValidationResponseDto validate(@PathVariable int year, @RequestParam long termId,
                                          @AuthenticationPrincipal ApiPrincipal actor) {
        boolean updateWorkflowStatus = "COORDINATOR".equals(actor.role());
        return ValidationResponseDto.from(timetables.validateYear(termId, year, actor.departmentId(), updateWorkflowStatus));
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

    public record AssignmentOptions(List<SubjectOption> subjects,List<IdLabel> divisions,List<FacultyOption> faculty,List<RoomOption> rooms,List<AllocationPair> allocations,List<EligibilityPair> eligibility) { }
    public record SubjectOption(long id,String code,String name,String type,String requiredRoomType,int requiredConsecutivePeriods) { }
    public record IdLabel(long id,String label) { }
    public record FacultyOption(long id,String code,String name,int maxWeeklyHours,int assignedPeriods,boolean unavailable) { }
    public record RoomOption(long id,String code,String type,String occupiedBy) { }
    public record AllocationPair(long divisionId,long subjectId) { }
    public record EligibilityPair(long subjectId,long facultyId) { }
    public record GridViewOptions(List<ViewOption> divisions,List<FacultyOption> faculty,List<ViewOption> rooms,List<ViewSubject> subjects) { }
    public record ViewOption(long id,String code,String name) { }
    public record ViewSubject(long id,String code,String name,String type) { }
}
