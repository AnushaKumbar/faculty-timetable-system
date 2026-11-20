package com.team13.timetable.e1.service;

import com.team13.timetable.e1.exception.AllocationConflictException;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e1.model.AllocationItem;
import com.team13.timetable.e1.model.AllocationSnapshot;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Stores immutable, complete allocation versions. A valid HOD change makes one new
 * version current; old snapshots remain available for generation-run auditing.
 */
@Service
public class AllocationVersionService {

    private final JdbcTemplate jdbcTemplate;

    public AllocationVersionService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public Optional<AllocationSnapshot> latestApproved(long termId, int yearNo) {
        validateYear(yearNo);
        List<VersionHeader> headers = jdbcTemplate.query("""
                        SELECT id, version_no, fingerprint, created_at
                        FROM academic_allocation_version
                        WHERE term_id = ? AND year_no = ?
                          AND version_status = 'APPROVED' AND current_marker = 1
                        """,
                (row, index) -> new VersionHeader(
                        row.getLong("id"), row.getInt("version_no"), row.getString("fingerprint"),
                        row.getTimestamp("created_at")),
                termId, yearNo);
        if (headers.isEmpty()) {
            return Optional.empty();
        }
        VersionHeader header = headers.getFirst();
        return Optional.of(toSnapshot(termId, yearNo, header));
    }

    @Transactional
    public AllocationSnapshot addAssignment(
            long termId, int yearNo, long actorUserId, AllocationItem assignment) {
        lockAllocationYear(termId, yearNo);
        validateAssignment(termId, yearNo, assignment);
        AllocationSnapshot current = loadCurrent(termId, yearNo).orElse(null);
        List<AllocationItem> next = current == null
                ? new ArrayList<>()
                : new ArrayList<>(current.assignments());
        if (next.stream().anyMatch(item -> samePair(item, assignment))) {
            throw new AllocationConflictException("That subject is already allocated to this division.");
        }
        next.add(assignment);
        AllocationSnapshot saved = saveNextVersion(termId, yearNo, actorUserId, current, next);
        auditMutation(termId, yearNo, actorUserId, saved, "ALLOCATION_ADDED");
        return saved;
    }

    @Transactional
    public AllocationSnapshot updateWeeklyHours(
            long termId, int yearNo, long actorUserId, long divisionId, long subjectId, int weeklyHours) {
        if (weeklyHours <= 0) {
            throw new IllegalArgumentException("Weekly hours must be greater than zero.");
        }
        lockAllocationYear(termId, yearNo);
        validateAssignment(termId, yearNo, new AllocationItem(divisionId, subjectId, weeklyHours));
        AllocationSnapshot current = loadCurrent(termId, yearNo)
                .orElseThrow(() -> new AllocationNotFoundException("No approved allocation exists for this year."));
        List<AllocationItem> next = new ArrayList<>(current.assignments());
        int index = findPairIndex(next, divisionId, subjectId);
        if (index < 0) {
            throw new AllocationNotFoundException("The division-subject assignment does not exist.");
        }
        next.set(index, new AllocationItem(divisionId, subjectId, weeklyHours));
        AllocationSnapshot saved = saveNextVersion(termId, yearNo, actorUserId, current, next);
        auditMutation(termId, yearNo, actorUserId, saved, "ALLOCATION_HOURS_UPDATED");
        return saved;
    }

    @Transactional
    public AllocationSnapshot deleteAssignment(
            long termId, int yearNo, long actorUserId, long divisionId, long subjectId) {
        lockAllocationYear(termId, yearNo);
        AllocationSnapshot current = loadCurrent(termId, yearNo)
                .orElseThrow(() -> new AllocationNotFoundException("No approved allocation exists for this year."));
        List<AllocationItem> next = new ArrayList<>(current.assignments());
        int index = findPairIndex(next, divisionId, subjectId);
        if (index < 0) {
            throw new AllocationNotFoundException("The division-subject assignment does not exist.");
        }
        next.remove(index);
        AllocationSnapshot saved = saveNextVersion(termId, yearNo, actorUserId, current, next);
        auditMutation(termId, yearNo, actorUserId, saved, "ALLOCATION_REMOVED");
        return saved;
    }

    private void lockAllocationYear(long termId, int yearNo) {
        validateYear(yearNo);
        List<Long> rows = jdbcTemplate.query("""
                        SELECT id FROM term_year_config
                        WHERE term_id = ? AND year_no = ? FOR UPDATE
                        """,
                (row, index) -> row.getLong("id"), termId, yearNo);
        if (rows.isEmpty()) {
            throw new AllocationNotFoundException("No year configuration exists for this term and year.");
        }
    }

    private void auditMutation(long termId, int yearNo, long actorUserId, AllocationSnapshot snapshot, String action) {
        Long departmentId = jdbcTemplate.queryForObject("SELECT department_id FROM semester_term WHERE id=?", Long.class, termId);
        jdbcTemplate.update("""
                INSERT INTO audit_log (department_id, actor_user_id, action, entity_type, entity_id, detail)
                VALUES (?, ?, ?, 'ALLOCATION_VERSION', ?, JSON_OBJECT('termId', ?, 'yearNo', ?, 'versionNo', ?, 'fingerprint', ?))
                """, departmentId, actorUserId, action, Long.toString(snapshot.versionId()), termId, yearNo,
                snapshot.versionNo(), snapshot.fingerprint());
    }

    private Optional<AllocationSnapshot> loadCurrent(long termId, int yearNo) {
        List<VersionHeader> headers = jdbcTemplate.query("""
                        SELECT id, version_no, fingerprint, created_at
                        FROM academic_allocation_version
                        WHERE term_id = ? AND year_no = ?
                          AND version_status = 'APPROVED' AND current_marker = 1
                        FOR UPDATE
                        """,
                (row, index) -> new VersionHeader(
                        row.getLong("id"), row.getInt("version_no"), row.getString("fingerprint"),
                        row.getTimestamp("created_at")),
                termId, yearNo);
        if (headers.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(toSnapshot(termId, yearNo, headers.getFirst()));
    }

    private AllocationSnapshot toSnapshot(long termId, int yearNo, VersionHeader header) {
        List<AllocationItem> items = jdbcTemplate.query("""
                        SELECT division_id, subject_id, weekly_hours
                        FROM division_subject_allocation
                        WHERE allocation_version_id = ?
                        ORDER BY division_id, subject_id
                        """,
                (row, index) -> new AllocationItem(
                        row.getLong("division_id"), row.getLong("subject_id"), row.getInt("weekly_hours")),
                header.id());
        return new AllocationSnapshot(header.id(), termId, yearNo, header.versionNo(), header.fingerprint(),
                header.createdAt().toInstant(), items);
    }

    private AllocationSnapshot saveNextVersion(
            long termId, int yearNo, long actorUserId, AllocationSnapshot current, List<AllocationItem> assignments) {
        assignments.sort(Comparator.comparingLong(AllocationItem::divisionId)
                .thenComparingLong(AllocationItem::subjectId));
        String fingerprint = fingerprint(assignments);
        int nextVersionNo = current == null ? 1 : current.versionNo() + 1;

        if (current != null) {
            jdbcTemplate.update("""
                    UPDATE academic_allocation_version
                    SET version_status = 'SUPERSEDED', current_marker = NULL
                    WHERE id = ? AND current_marker = 1
                    """, current.versionId());
        }

        jdbcTemplate.update("""
                INSERT INTO academic_allocation_version
                    (term_id, year_no, version_no, version_status, current_marker, fingerprint, created_by)
                VALUES (?, ?, ?, 'APPROVED', 1, ?, ?)
                """, termId, yearNo, nextVersionNo, fingerprint, actorUserId);
        Long versionId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (versionId == null) {
            throw new IllegalStateException("MySQL did not return the new allocation version id.");
        }

        for (AllocationItem item : assignments) {
            jdbcTemplate.update("""
                    INSERT INTO division_subject_allocation
                        (allocation_version_id, division_id, subject_id, weekly_hours)
                    VALUES (?, ?, ?, ?)
                    """, versionId, item.divisionId(), item.subjectId(), item.weeklyHours());
        }

        return latestApproved(termId, yearNo)
                .orElseThrow(() -> new IllegalStateException("Saved allocation version could not be read back."));
    }

    private void validateAssignment(long termId, int yearNo, AllocationItem assignment) {
        validateYear(yearNo);
        if (assignment == null || assignment.divisionId() <= 0 || assignment.subjectId() <= 0
                || assignment.weeklyHours() <= 0) {
            throw new IllegalArgumentException("A valid division, subject and positive weekly hours are required.");
        }
        List<Long> departmentIds = jdbcTemplate.query("SELECT department_id FROM semester_term WHERE id = ?",
                (row, index) -> row.getLong(1), termId);
        if (departmentIds.isEmpty()) {
            throw new AllocationNotFoundException("The requested term does not exist.");
        }
        long departmentId = departmentIds.getFirst();
        Integer divisionCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM division
                WHERE id = ? AND department_id = ? AND year_no = ? AND active = TRUE
                """, Integer.class, assignment.divisionId(), departmentId, yearNo);
        if (divisionCount == null || divisionCount == 0) {
            throw new AllocationNotFoundException("The division is not active in this department and academic year.");
        }
        Integer subjectCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM subject
                WHERE id = ? AND department_id = ? AND year_no = ? AND active = TRUE
                """, Integer.class, assignment.subjectId(), departmentId, yearNo);
        if (subjectCount == null || subjectCount == 0) {
            throw new AllocationNotFoundException("The subject is not active in this department and academic year.");
        }
    }

    private static int findPairIndex(List<AllocationItem> items, long divisionId, long subjectId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).divisionId() == divisionId && items.get(i).subjectId() == subjectId) {
                return i;
            }
        }
        return -1;
    }

    private static boolean samePair(AllocationItem left, AllocationItem right) {
        return left.divisionId() == right.divisionId() && left.subjectId() == right.subjectId();
    }

    private static void validateYear(int yearNo) {
        if (yearNo < 1 || yearNo > 4) {
            throw new IllegalArgumentException("Academic year must be between 1 and 4.");
        }
    }

    private static String fingerprint(List<AllocationItem> assignments) {
        String canonical = assignments.stream()
                .sorted(Comparator.comparingLong(AllocationItem::divisionId)
                        .thenComparingLong(AllocationItem::subjectId))
                .map(item -> item.divisionId() + ":" + item.subjectId() + ":" + item.weeklyHours())
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.", impossible);
        }
    }

    private record VersionHeader(long id, int versionNo, String fingerprint, Timestamp createdAt) {
    }
}
