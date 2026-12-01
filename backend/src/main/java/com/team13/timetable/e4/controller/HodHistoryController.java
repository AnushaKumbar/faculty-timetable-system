package com.team13.timetable.e4.controller;

import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/hod/terms/{termId}/history")
@PreAuthorize("hasRole('ADMIN_HOD') and @departmentAccess.owns(authentication, #termId)")
public class HodHistoryController {
    private final JdbcTemplate jdbc;
    public HodHistoryController(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    @GetMapping
    public HistoryView history(@PathVariable long termId, @AuthenticationPrincipal ApiPrincipal actor) {
        List<VersionRow> versions=jdbc.query("""
                SELECT y.year_no,v.version_no,v.fingerprint,u.username,v.created_at
                FROM timetable_version v JOIN year_timetable y ON y.id=v.year_timetable_id
                JOIN app_user u ON u.id=v.created_by JOIN semester_term t ON t.id=y.term_id
                WHERE y.term_id=? AND t.department_id=? ORDER BY y.year_no,v.version_no DESC
                """,(rs,i)->new VersionRow(rs.getInt(1),rs.getInt(2),rs.getString(3),rs.getString(4),rs.getTimestamp(5).toInstant()),termId,actor.departmentId());
        List<ApprovalRow> approvals=jdbc.query("""
                SELECT a.decision,a.remarks,u.username,a.created_at
                FROM approval_record a JOIN master_timetable m ON m.id=a.master_timetable_id
                JOIN semester_term t ON t.id=m.term_id JOIN app_user u ON u.id=a.acted_by
                WHERE m.term_id=? AND t.department_id=? ORDER BY a.created_at DESC
                """,(rs,i)->new ApprovalRow(rs.getString(1),rs.getString(2),rs.getString(3),rs.getTimestamp(4).toInstant()),termId,actor.departmentId());
        List<AuditRow> audit=jdbc.query("""
                SELECT a.action,a.entity_type,a.entity_id,a.old_status,a.new_status,a.reason,u.username,a.created_at
                FROM audit_log a LEFT JOIN app_user u ON u.id=a.actor_user_id
                WHERE a.department_id=? ORDER BY a.created_at DESC LIMIT 200
                """,(rs,i)->new AuditRow(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7),rs.getTimestamp(8).toInstant()),actor.departmentId());
        return new HistoryView(versions,approvals,audit);
    }
    public record HistoryView(List<VersionRow> versions,List<ApprovalRow> approvals,List<AuditRow> audit) { }
    public record VersionRow(int yearNo,int versionNo,String fingerprint,String createdBy,Instant createdAt) { }
    public record ApprovalRow(String decision,String remarks,String actedBy,Instant createdAt) { }
    public record AuditRow(String action,String entityType,String entityId,String oldStatus,String newStatus,String reason,String actor,Instant createdAt) { }
}
