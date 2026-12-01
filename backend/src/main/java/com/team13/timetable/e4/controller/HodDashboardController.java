package com.team13.timetable.e4.controller;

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
@RequestMapping("/api/hod/dashboard")
@PreAuthorize("hasRole('ADMIN_HOD')")
public class HodDashboardController {
    private final JdbcTemplate jdbc;
    public HodDashboardController(JdbcTemplate jdbc){this.jdbc=jdbc;}

    @GetMapping
    public Overview overview(@RequestParam long termId,@AuthenticationPrincipal ApiPrincipal actor){
        Integer owned=jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE id=? AND department_id=?",Integer.class,termId,actor.departmentId());
        if(owned==null||owned==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,"Term is outside your department.");
        int faculty=count("SELECT COUNT(*) FROM faculty WHERE department_id=? AND active=TRUE",actor.departmentId());
        int subjects=count("SELECT COUNT(*) FROM subject WHERE department_id=? AND active=TRUE",actor.departmentId());
        int divisions=count("SELECT COUNT(*) FROM division WHERE department_id=? AND active=TRUE",actor.departmentId());
        int classrooms=count("SELECT COUNT(*) FROM room WHERE department_id=? AND active=TRUE AND room_type='CLASSROOM'",actor.departmentId());
        int labs=count("SELECT COUNT(*) FROM room WHERE department_id=? AND active=TRUE AND room_type='LAB'",actor.departmentId());
        List<YearAllocations> allocations=jdbc.query("""
                SELECT y.year_no,COUNT(a.id) allocationCount FROM term_year_config y
                LEFT JOIN academic_allocation_version v ON v.term_id=y.term_id AND v.year_no=y.year_no AND v.current_marker=1 AND v.version_status='APPROVED'
                LEFT JOIN division_subject_allocation a ON a.allocation_version_id=v.id
                WHERE y.term_id=? GROUP BY y.year_no ORDER BY y.year_no
                """,(rs,i)->new YearAllocations(rs.getInt(1),rs.getInt(2)),termId);
        return new Overview(faculty,subjects,divisions,classrooms,labs,allocations);
    }
    private int count(String sql,long departmentId){Integer value=jdbc.queryForObject(sql,Integer.class,departmentId);return value==null?0:value;}
    public record Overview(int facultyCount,int subjectCount,int divisionCount,int classroomCount,int laboratoryCount,List<YearAllocations> allocationsByYear){}
    public record YearAllocations(int yearNo,int allocationCount){}
}
