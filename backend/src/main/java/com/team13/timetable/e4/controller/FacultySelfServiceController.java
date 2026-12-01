package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.FacultyTimetableDto;
import com.team13.timetable.common.dto.RoomTypeDto;
import com.team13.timetable.common.dto.SubjectTypeDto;
import com.team13.timetable.common.dto.TimetableEntryDto;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/faculty/me")
@PreAuthorize("hasRole('FACULTY')")
public class FacultySelfServiceController {
    private final JdbcTemplate jdbc;
    public FacultySelfServiceController(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    @GetMapping("/timetable")
    public FacultyTimetableDto timetable(@RequestParam long termId, @AuthenticationPrincipal ApiPrincipal principal) {
        List<FacultySummary> facultyRows=jdbc.query("""
                SELECT f.id,f.faculty_code,f.display_name,c.max_weekly_hours,t.term_code,t.academic_year,t.semester_no
                FROM faculty f JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                JOIN semester_term t ON t.id=c.term_id
                WHERE f.user_id=? AND f.department_id=? AND f.active=TRUE
                """,(row,index)->new FacultySummary(row.getLong(1),row.getString(2),row.getString(3),row.getInt(4),row.getString(5),row.getString(6),row.getInt(7)),
                termId,principal.userId(),principal.departmentId());
        if(facultyRows.isEmpty()) throw new AllocationNotFoundException("No faculty profile is linked to this account for the selected term.");
        FacultySummary faculty=facultyRows.getFirst();
        List<TimetableEntryDto> entries=jdbc.query("""
                SELECT e.id,s.year_no,d.id division_id,d.division_code,d.strength,s.id subject_id,s.subject_code,s.subject_type,COALESCE(s.required_room_type,IF(s.subject_type='LAB','LAB','CLASSROOM')) required_room_type,s.required_consecutive_periods,
                       f.id faculty_id,f.faculty_code,c.max_weekly_hours,r.id room_id,r.room_code,r.room_type,r.capacity,e.day_no,e.period_no
                FROM master_timetable m JOIN master_version mv ON mv.master_timetable_id=m.id AND mv.version_no=m.current_version_no
                JOIN master_version_year mvy ON mvy.master_version_id=mv.id
                JOIN timetable_version_entry e ON e.timetable_version_id=mvy.timetable_version_id
                JOIN semester_term t ON t.id=m.term_id JOIN division d ON d.id=e.division_id JOIN subject s ON s.id=e.subject_id
                JOIN faculty f ON f.id=e.faculty_id JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=t.id JOIN room r ON r.id=e.room_id
                WHERE m.term_id=? AND m.status='PUBLISHED' AND f.id=? ORDER BY s.year_no,d.division_code,e.day_no,e.period_no
                """,(row,index)->new TimetableEntryDto(row.getLong("id"),row.getInt("year_no"),row.getLong("division_id"),
                row.getString("division_code"),row.getInt("strength"),row.getLong("subject_id"),row.getString("subject_code"),
                SubjectTypeDto.valueOf(row.getString("subject_type")),row.getLong("faculty_id"),row.getString("faculty_code"),
                row.getInt("max_weekly_hours"),row.getLong("room_id"),row.getString("room_code"),
                RoomTypeDto.valueOf(row.getString("room_type")),row.getInt("capacity"),row.getInt("day_no"),row.getInt("period_no"),RoomTypeDto.valueOf(row.getString("required_room_type")),row.getInt("required_consecutive_periods")),termId,faculty.id());
        int maximum=facultyRows.getFirst().maxWeeklyHours();
        return new FacultyTimetableDto(termId,faculty.termCode(),faculty.academicYear(),faculty.semesterNo(),faculty.code(),faculty.name(),entries.size(),maximum,entries);
    }

    @GetMapping("/workload")
    public FacultyTimetableDto workload(@RequestParam long termId, @AuthenticationPrincipal ApiPrincipal principal) {
        return timetable(termId,principal);
    }

    @GetMapping("/availability")
    public List<AvailabilityDto> availability(@RequestParam long termId, @AuthenticationPrincipal ApiPrincipal principal) {
        long facultyId = linkedFacultyId(termId, principal);
        return jdbc.query("SELECT day_no,period_no,availability_type FROM faculty_availability WHERE faculty_id=? AND term_id=? ORDER BY day_no,period_no",
                (row,index)->new AvailabilityDto(row.getInt(1),row.getInt(2),row.getString(3)),facultyId,termId);
    }

    @PutMapping("/availability")
    @Transactional
    public AvailabilityDto updateAvailability(@RequestParam long termId, @AuthenticationPrincipal ApiPrincipal principal,
                                               @Valid @RequestBody AvailabilityRequest request) {
        long facultyId=linkedFacultyId(termId,principal);
        Integer outside=jdbc.queryForObject("SELECT COUNT(*) FROM term_year_config WHERE term_id=? AND (working_days_per_week<? OR periods_per_day<?)",
                Integer.class,termId,request.dayNo(),request.periodNo());
        if(outside==null || outside>0) throw new IllegalArgumentException("That day or period is outside the configured calendar.");
        if(!List.of("UNAVAILABLE","PREFERRED").contains(request.availabilityType())) throw new IllegalArgumentException("Availability type must be UNAVAILABLE or PREFERRED.");
        jdbc.update("""
                INSERT INTO faculty_availability (faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,?,?,?)
                ON DUPLICATE KEY UPDATE availability_type=VALUES(availability_type)
                """,facultyId,termId,request.dayNo(),request.periodNo(),request.availabilityType());
        jdbc.update("INSERT INTO audit_log (department_id,actor_user_id,action,entity_type,entity_id,detail) VALUES (?,?,?,?,?,JSON_OBJECT('termId',?,'dayNo',?,'periodNo',?,'type',?))",
                principal.departmentId(),principal.userId(),"FACULTY_AVAILABILITY_UPDATED","FACULTY",Long.toString(facultyId),termId,request.dayNo(),request.periodNo(),request.availabilityType());
        return new AvailabilityDto(request.dayNo(),request.periodNo(),request.availabilityType());
    }

    @DeleteMapping("/availability")
    @Transactional
    public ResponseEntity<Void> deleteAvailability(@RequestParam long termId,@Positive @RequestParam int dayNo,
                                                     @Positive @RequestParam int periodNo,
                                                     @AuthenticationPrincipal ApiPrincipal principal) {
        long facultyId=linkedFacultyId(termId,principal);
        int removed=jdbc.update("DELETE FROM faculty_availability WHERE faculty_id=? AND term_id=? AND day_no=? AND period_no=?",
                facultyId,termId,dayNo,periodNo);
        if(removed==0)throw new AllocationNotFoundException("No availability preference exists for that slot.");
        jdbc.update("INSERT INTO audit_log (department_id,actor_user_id,action,entity_type,entity_id,detail) VALUES (?,?,?,?,?,JSON_OBJECT('termId',?,'dayNo',?,'periodNo',?))",
                principal.departmentId(),principal.userId(),"FACULTY_AVAILABILITY_REMOVED","FACULTY",Long.toString(facultyId),termId,dayNo,periodNo);
        return ResponseEntity.noContent().build();
    }

    private long linkedFacultyId(long termId, ApiPrincipal principal) {
        List<Long> ids=jdbc.query("SELECT f.id FROM faculty f JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=? WHERE f.user_id=? AND f.department_id=? AND f.active=TRUE",
                (row,index)->row.getLong(1),termId,principal.userId(),principal.departmentId());
        if(ids.isEmpty()) throw new AllocationNotFoundException("No faculty profile is linked to this account for the selected term.");
        return ids.getFirst();
    }

    public record AvailabilityRequest(@Positive int dayNo,@Positive int periodNo,@NotBlank String availabilityType) { }
    public record AvailabilityDto(int dayNo,int periodNo,String availabilityType) { }

    private record FacultySummary(long id,String code,String name,int maxWeeklyHours,String termCode,String academicYear,int semesterNo) { }
}
