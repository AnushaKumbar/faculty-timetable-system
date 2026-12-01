package com.team13.timetable.e4.service;

import com.team13.timetable.e1.exception.AllocationNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/** Read-only summaries for checking resource load before and after timetable generation. */
@Service
public class ResourceReportService {
    private final JdbcTemplate jdbc;

    public ResourceReportService(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public ResourceReport read(long termId,int year,long departmentId) {
        Integer termExists=jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE id=? AND department_id=?",Integer.class,termId,departmentId);
        if(termExists==null||termExists==0)throw new AllocationNotFoundException("Term does not exist in this department.");
        List<String> statuses=jdbc.query("SELECT status FROM year_timetable WHERE term_id=? AND year_no=?",
                (row,index)->row.getString(1),termId,year);
        String status=statuses.isEmpty()?"NOT_STARTED":statuses.getFirst();
        List<FacultyLoad> faculty=jdbc.query("""
                SELECT f.id,f.faculty_code,f.display_name,c.max_weekly_hours,
                       COUNT(DISTINCT e.id) year_assigned_periods,COUNT(DISTINCT term_entry.id) term_assigned_periods
                FROM faculty f LEFT JOIN faculty_term_config c ON c.faculty_id=f.id AND c.term_id=?
                LEFT JOIN year_timetable y ON y.term_id=? AND y.year_no=?
                LEFT JOIN timetable_entry e ON e.year_timetable_id=y.id AND e.faculty_id=f.id
                LEFT JOIN year_timetable all_years ON all_years.term_id=?
                LEFT JOIN timetable_entry term_entry ON term_entry.year_timetable_id=all_years.id AND term_entry.faculty_id=f.id
                WHERE f.department_id=? AND f.active=TRUE
                GROUP BY f.id,f.faculty_code,f.display_name,c.max_weekly_hours ORDER BY f.display_name
                """,(row,index)->new FacultyLoad(row.getLong(1),row.getString(2),row.getString(3),
                row.getObject(4,Integer.class),row.getInt(5),row.getInt(6)),termId,termId,year,termId,departmentId);
        List<RoomLoad> rooms=jdbc.query("""
                SELECT r.id,r.room_code,r.name,r.room_type,r.capacity,r.building,COUNT(e.id) assigned_periods
                FROM room r LEFT JOIN year_timetable y ON y.term_id=? AND y.year_no=?
                LEFT JOIN timetable_entry e ON e.year_timetable_id=y.id AND e.room_id=r.id
                WHERE r.department_id=? AND r.active=TRUE
                GROUP BY r.id,r.room_code,r.name,r.room_type,r.capacity,r.building ORDER BY r.room_type,r.room_code
                """,(row,index)->new RoomLoad(row.getLong(1),row.getString(2),row.getString(3),row.getString(4),row.getInt(5),row.getString(6),row.getInt(7)),termId,year,departmentId);
        List<RoomSlot> roomSlots=jdbc.query("""
                SELECT r.room_code,d.division_code,e.day_no,e.period_no,f.display_name,s.subject_code
                FROM year_timetable y JOIN timetable_entry e ON e.year_timetable_id=y.id
                JOIN room r ON r.id=e.room_id JOIN division d ON d.id=e.division_id
                JOIN faculty f ON f.id=e.faculty_id JOIN subject s ON s.id=e.subject_id
                WHERE y.term_id=? AND y.year_no=? ORDER BY e.day_no,e.period_no,r.room_code
                """,(row,index)->new RoomSlot(row.getString(1),row.getString(2),row.getInt(3),row.getInt(4),row.getString(5),row.getString(6)),termId,year);
        List<FacultyAvailability> availability=jdbc.query("""
                SELECT f.faculty_code,f.display_name,a.day_no,a.period_no,a.availability_type
                FROM faculty_availability a JOIN faculty f ON f.id=a.faculty_id
                WHERE a.term_id=? AND f.department_id=? AND f.active=TRUE
                ORDER BY f.display_name,a.day_no,a.period_no
                """,(row,index)->new FacultyAvailability(row.getString(1),row.getString(2),row.getInt(3),row.getInt(4),row.getString(5)),termId,departmentId);
        List<BreakSlot> breaks=jdbc.query("""
                SELECT DISTINCT n.day_no,n.period_no,n.label FROM non_teaching_period n
                JOIN term_year_config c ON c.id=n.term_year_config_id WHERE c.term_id=? AND c.year_no=?
                ORDER BY n.day_no,n.period_no
                """,(row,index)->new BreakSlot(row.getInt(1),row.getInt(2),row.getString(3)),termId,year);
        return new ResourceReport(termId,year,status,faculty,rooms,roomSlots,availability,breaks);
    }

    public record ResourceReport(long termId,int yearNo,String timetableStatus,List<FacultyLoad> faculty,
                                  List<RoomLoad> rooms,List<RoomSlot> roomSlots,
                                  List<FacultyAvailability> facultyAvailability,List<BreakSlot> nonTeachingPeriods) { }
    public record FacultyLoad(long id,String code,String name,Integer maximumWeeklyPeriods,
                              int assignedPeriods,int termAssignedPeriods) { }
    public record RoomLoad(long id,String code,String name,String type,int capacity,String building,int assignedPeriods) { }
    public record RoomSlot(String roomCode,String divisionCode,int dayNo,int periodNo,String facultyName,String subjectCode) { }
    public record FacultyAvailability(String facultyCode,String facultyName,int dayNo,int periodNo,String availabilityType) { }
    public record BreakSlot(int dayNo,int periodNo,String label) { }
}
