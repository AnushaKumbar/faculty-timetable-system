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
                SELECT e.id,s.year_no,d.id division_id,d.division_code,d.strength,s.id subject_id,s.subject_code,s.subject_type,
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
                RoomTypeDto.valueOf(row.getString("room_type")),row.getInt("capacity"),row.getInt("day_no"),row.getInt("period_no")),termId,faculty.id());
        int maximum=facultyRows.getFirst().maxWeeklyHours();
        return new FacultyTimetableDto(termId,faculty.termCode(),faculty.academicYear(),faculty.semesterNo(),faculty.code(),faculty.name(),entries.size(),maximum,entries);
    }

    @GetMapping("/workload")
    public FacultyTimetableDto workload(@RequestParam long termId, @AuthenticationPrincipal ApiPrincipal principal) {
        return timetable(termId,principal);
    }

    private record FacultySummary(long id,String code,String name,int maxWeeklyHours,String termCode,String academicYear,int semesterNo) { }
}
