package com.team13.timetable.e4.controller;

import com.team13.timetable.common.dto.TermSummaryDto;
import com.team13.timetable.common.dto.TermYearConfigDto;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/terms")
@PreAuthorize("isAuthenticated()")
public class TermController {
    private final JdbcTemplate jdbc;
    public TermController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    public List<TermSummaryDto> list(@AuthenticationPrincipal ApiPrincipal principal) {
        return jdbc.query("SELECT id,term_code,academic_year,semester_no FROM semester_term WHERE department_id=? ORDER BY academic_year DESC,semester_no DESC",
                (row,index)->new TermSummaryDto(row.getLong(1),row.getString(2),row.getString(3),row.getInt(4)),principal.departmentId());
    }

    @GetMapping("/{termId}/years/{year}/config")
    public TermYearConfigDto yearConfig(@PathVariable long termId, @PathVariable int year,
                                        @AuthenticationPrincipal ApiPrincipal principal) {
        if (year < 1 || year > 4) throw new IllegalArgumentException("Academic year must be between 1 and 4.");
        var configs = jdbc.query("SELECT c.year_no,c.working_days_per_week,c.periods_per_day FROM term_year_config c JOIN semester_term t ON t.id=c.term_id WHERE c.term_id=? AND c.year_no=? AND t.department_id=?",
                (rows, index) -> {
                    int yearNo = rows.getInt(1);
                    int periodsPerDay = rows.getInt(3);
                    List<TermYearConfigDto.PeriodTimeDto> periodTimes = jdbc.query(
                            "SELECT period_no,start_time,end_time FROM term_period_time WHERE term_id=? AND period_no<=? ORDER BY period_no",
                            (timeRow, timeIndex) -> new TermYearConfigDto.PeriodTimeDto(
                                    timeRow.getInt(1), timeRow.getTime(2).toLocalTime().toString(), timeRow.getTime(3).toLocalTime().toString()),
                            termId, periodsPerDay);
                    List<TermYearConfigDto.BreakPeriodDto> breaks = jdbc.query(
                            "SELECT day_no,period_no,label FROM non_teaching_period WHERE term_year_config_id=(SELECT id FROM term_year_config WHERE term_id=? AND year_no=?) ORDER BY day_no,period_no",
                            (breakRow, breakIndex) -> new TermYearConfigDto.BreakPeriodDto(
                                    breakRow.getInt(1), breakRow.getInt(2), breakRow.getString(3)), termId, yearNo);
                    return new TermYearConfigDto(yearNo, rows.getInt(2), periodsPerDay, periodTimes, breaks);
                },
                termId, year, principal.departmentId());
        if (configs.isEmpty()) throw new AllocationNotFoundException("No calendar configuration exists for this year and term.");
        return configs.getFirst();
    }
}
