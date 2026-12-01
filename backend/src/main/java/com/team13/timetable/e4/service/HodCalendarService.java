package com.team13.timetable.e4.service;

import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Time;
import java.time.LocalTime;
import java.util.List;

/** HOD-owned term calendar configuration, stored in the existing per-year calendar tables. */
@Service
public class HodCalendarService {
    private final JdbcTemplate jdbc;
    private final TermScheduleInvalidationService scheduleInvalidation;

    public HodCalendarService(JdbcTemplate jdbc, TermScheduleInvalidationService scheduleInvalidation) {
        this.jdbc = jdbc;
        this.scheduleInvalidation = scheduleInvalidation;
    }

    public CalendarResponse read(long termId, ApiPrincipal actor) {
        requireOwnedTerm(termId, actor.departmentId());
        List<YearCalendar> years = jdbc.query("""
                SELECT year_no,working_days_per_week,periods_per_day,generation_timeout_seconds
                FROM term_year_config WHERE term_id=? ORDER BY year_no
                """, (row,index)->new YearCalendar(row.getInt(1),row.getInt(2),row.getInt(3),row.getInt(4)), termId);
        if (years.size() != 4) throw new IllegalStateException("Calendar configuration must exist for all four years.");
        List<NonTeachingPeriod> breaks = jdbc.query("""
                SELECT DISTINCT n.day_no,n.period_no,n.label FROM non_teaching_period n
                JOIN term_year_config c ON c.id=n.term_year_config_id
                WHERE c.term_id=? ORDER BY n.day_no,n.period_no
                """, (row,index)->new NonTeachingPeriod(row.getInt(1),row.getInt(2),row.getString(3)), termId);
        List<PeriodTime> periodTimes=jdbc.query("SELECT period_no,TIME_FORMAT(start_time,'%H:%i'),TIME_FORMAT(end_time,'%H:%i') FROM term_period_time WHERE term_id=? ORDER BY period_no",
                (row,index)->new PeriodTime(row.getInt(1),row.getString(2),row.getString(3)),termId);
        return new CalendarResponse(years, breaks,periodTimes);
    }

    @Transactional
    public CalendarResponse update(long termId, ApiPrincipal actor, CalendarUpdate request) {
        requireOwnedTerm(termId, actor.departmentId());
        List<Long> configIds = lockConfigIds(termId);
        if (configIds.size() != 4) throw new IllegalStateException("Calendar configuration must exist for all four years.");
        boolean changed=read(termId,actor).years().stream().anyMatch(year->year.workingDaysPerWeek()!=request.workingDaysPerWeek()
                ||year.periodsPerDay()!=request.periodsPerDay()||year.generationTimeoutSeconds()!=request.generationTimeoutSeconds());
        Integer outOfRangeBreaks=jdbc.queryForObject("SELECT COUNT(*) FROM non_teaching_period n JOIN term_year_config c ON c.id=n.term_year_config_id WHERE c.term_id=? AND (n.day_no>? OR n.period_no>?)",Integer.class,termId,request.workingDaysPerWeek(),request.periodsPerDay());
        Integer outOfRangeAvailability=jdbc.queryForObject("SELECT COUNT(*) FROM faculty_availability WHERE term_id=? AND (day_no>? OR period_no>?)",Integer.class,termId,request.workingDaysPerWeek(),request.periodsPerDay());
        Integer outOfRangeTimes=jdbc.queryForObject("SELECT COUNT(*) FROM term_period_time WHERE term_id=? AND period_no>?",Integer.class,termId,request.periodsPerDay());
        if((outOfRangeBreaks!=null&&outOfRangeBreaks>0)||(outOfRangeAvailability!=null&&outOfRangeAvailability>0)||(outOfRangeTimes!=null&&outOfRangeTimes>0))
            throw new IllegalArgumentException("Remove break slots, period times and faculty preferences outside the new calendar before reducing its dimensions.");
        for (long configId : configIds) {
            jdbc.update("UPDATE term_year_config SET working_days_per_week=?,periods_per_day=?,generation_timeout_seconds=? WHERE id=?",
                    request.workingDaysPerWeek(),request.periodsPerDay(),request.generationTimeoutSeconds(),configId);
        }
        if(changed){scheduleInvalidation.invalidateForConstraintChange(termId);audit(actor,"TERM_CALENDAR_UPDATED","TERM",termId);}
        return read(termId,actor);
    }

    @Transactional
    public CalendarResponse addNonTeachingPeriod(long termId, ApiPrincipal actor, NonTeachingPeriodRequest request) {
        requireOwnedTerm(termId,actor.departmentId());
        List<Long> configIds=lockConfigIds(termId);
        if(configIds.size()!=4)throw new IllegalStateException("Calendar configuration must exist for all four years.");
        List<YearCalendar> years = read(termId,actor).years();
        for (YearCalendar year : years) {
            if (request.dayNo()>year.workingDaysPerWeek() || request.periodNo()>year.periodsPerDay())
                throw new IllegalArgumentException("The break slot is outside the configured calendar.");
        }
        List<NonTeachingPeriod> currentBreaks=read(termId,actor).nonTeachingPeriods().stream()
                .filter(item->item.dayNo()==request.dayNo()&&item.periodNo()==request.periodNo()).toList();
        boolean changed=currentBreaks.size()!=1||!currentBreaks.getFirst().label().equals(request.label().trim());
        for(long configId:configIds){
            Integer existing=jdbc.queryForObject("SELECT COUNT(*) FROM non_teaching_period WHERE term_year_config_id=? AND day_no=? AND period_no=?",Integer.class,configId,request.dayNo(),request.periodNo());
            if(existing!=null && existing>0)jdbc.update("UPDATE non_teaching_period SET label=? WHERE term_year_config_id=? AND day_no=? AND period_no=?",request.label().trim(),configId,request.dayNo(),request.periodNo());
            else jdbc.update("INSERT INTO non_teaching_period(term_year_config_id,day_no,period_no,label) VALUES (?,?,?,?)",configId,request.dayNo(),request.periodNo(),request.label().trim());
        }
        if(changed){scheduleInvalidation.invalidateForConstraintChange(termId);audit(actor,"TERM_BREAK_UPDATED","TERM",termId);}
        return read(termId,actor);
    }

    @Transactional
    public CalendarResponse removeNonTeachingPeriod(long termId, int dayNo, int periodNo, ApiPrincipal actor) {
        requireOwnedTerm(termId,actor.departmentId());
        List<Long> configIds=lockConfigIds(termId);
        if(configIds.size()!=4)throw new IllegalStateException("Calendar configuration must exist for all four years.");
        int deleted=jdbc.update("DELETE n FROM non_teaching_period n JOIN term_year_config c ON c.id=n.term_year_config_id WHERE c.term_id=? AND n.day_no=? AND n.period_no=?",termId,dayNo,periodNo);
        if(deleted==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Break slot not found.");
        scheduleInvalidation.invalidateForConstraintChange(termId);
        audit(actor,"TERM_BREAK_REMOVED","TERM",termId);
        return read(termId,actor);
    }

    @Transactional
    public CalendarResponse savePeriodTime(long termId,int periodNo,LocalTime startTime,LocalTime endTime,ApiPrincipal actor) {
        requireOwnedTerm(termId,actor.departmentId());
        List<Long> configs=lockConfigIds(termId);
        if(configs.size()!=4)throw new IllegalStateException("Calendar configuration must exist for all four years.");
        if(periodNo<1||startTime==null||endTime==null||!startTime.isBefore(endTime)||startTime.getSecond()!=0||endTime.getSecond()!=0
                ||startTime.getNano()!=0||endTime.getNano()!=0)
            throw new IllegalArgumentException("Period number and increasing start/end times are required.");
        Integer outside=jdbc.queryForObject("SELECT COUNT(*) FROM term_year_config WHERE term_id=? AND periods_per_day<?",Integer.class,termId,periodNo);
        if(outside==null||outside>0)throw new IllegalArgumentException("That period is outside the configured term calendar.");
        List<PeriodTime> existing=read(termId,actor).periodTimes();
        for(PeriodTime item:existing){
            LocalTime itemStart=LocalTime.parse(item.startTime()),itemEnd=LocalTime.parse(item.endTime());
            if(item.periodNo()<periodNo&&!itemEnd.isAfter(startTime))continue;
            if(item.periodNo()>periodNo&&!endTime.isAfter(itemStart))continue;
            if(item.periodNo()==periodNo)continue;
            throw new IllegalArgumentException("Period times must follow their period number and must not overlap.");
        }
        PeriodTime previous=existing.stream().filter(item->item.periodNo()==periodNo).findFirst().orElse(null);
        boolean changed=previous==null||!previous.startTime().equals(startTime.toString())||!previous.endTime().equals(endTime.toString());
        jdbc.update("INSERT INTO term_period_time(term_id,period_no,start_time,end_time) VALUES (?,?,?,?) ON DUPLICATE KEY UPDATE start_time=VALUES(start_time),end_time=VALUES(end_time)",
                termId,periodNo,Time.valueOf(startTime),Time.valueOf(endTime));
        if(changed)audit(actor,"TERM_PERIOD_TIME_UPDATED","TERM",termId);
        return read(termId,actor);
    }

    private void requireOwnedTerm(long termId,long departmentId) {
        Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE id=? AND department_id=?",Integer.class,termId,departmentId);
        if(exists==null||exists==0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND,"Term not found in this department.");
    }

    private List<Long> lockConfigIds(long termId) {
        return jdbc.query("SELECT id FROM term_year_config WHERE term_id=? ORDER BY year_no FOR UPDATE",
                (row,index)->row.getLong(1),termId);
    }

    private void audit(ApiPrincipal actor,String action,String type,long id) {
        jdbc.update("INSERT INTO audit_log(department_id,actor_user_id,action,entity_type,entity_id) VALUES (?,?,?,?,?)",
                actor.departmentId(),actor.userId(),action,type,Long.toString(id));
    }

    public record YearCalendar(int yearNo,int workingDaysPerWeek,int periodsPerDay,int generationTimeoutSeconds) { }
    public record NonTeachingPeriod(int dayNo,int periodNo,String label) { }
    public record CalendarResponse(List<YearCalendar> years,List<NonTeachingPeriod> nonTeachingPeriods,List<PeriodTime> periodTimes) { }
    public record CalendarUpdate(int workingDaysPerWeek,int periodsPerDay,int generationTimeoutSeconds) { }
    public record NonTeachingPeriodRequest(int dayNo,int periodNo,String label) { }
    public record PeriodTime(int periodNo,String startTime,String endTime) { }
}
