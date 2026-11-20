package com.team13.timetable.e1.service;

import com.team13.timetable.e1.exception.AllocationConflictException;
import com.team13.timetable.e1.exception.AllocationNotFoundException;
import com.team13.timetable.e1.model.AllocationItem;
import com.team13.timetable.e1.model.AllocationSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class AllocationVersionServiceIntegrationTest {

    @Autowired
    private AllocationVersionService allocationVersionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void eachHodMutationCreatesAnImmutableApprovedVersion() {
        Fixture fixture = fixture();

        AllocationSnapshot first = allocationVersionService.addAssignment(
                fixture.termId(), 1, fixture.hodUserId(), new AllocationItem(fixture.divisionId(), fixture.subjectOneId(), 3));
        AllocationSnapshot second = allocationVersionService.addAssignment(
                fixture.termId(), 1, fixture.hodUserId(), new AllocationItem(fixture.divisionId(), fixture.subjectTwoId(), 2));
        AllocationSnapshot third = allocationVersionService.updateWeeklyHours(
                fixture.termId(), 1, fixture.hodUserId(), fixture.divisionId(), fixture.subjectOneId(), 4);
        AllocationSnapshot fourth = allocationVersionService.deleteAssignment(
                fixture.termId(), 1, fixture.hodUserId(), fixture.divisionId(), fixture.subjectTwoId());

        assertEquals(1, first.versionNo());
        assertEquals(2, second.versionNo());
        assertEquals(3, third.versionNo());
        assertEquals(4, fourth.versionNo());
        assertEquals(64, fourth.fingerprint().length());
        assertEquals(1, fourth.assignments().size());
        assertEquals(4, fourth.assignments().getFirst().weeklyHours());

        Integer versionCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM academic_allocation_version WHERE term_id = ? AND year_no = 1
                """, Integer.class, fixture.termId());
        Integer retainedRows = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM division_subject_allocation a
                JOIN academic_allocation_version v ON v.id = a.allocation_version_id
                WHERE v.term_id = ? AND v.year_no = 1
                """, Integer.class, fixture.termId());
        Integer currentCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM academic_allocation_version
                WHERE term_id = ? AND year_no = 1 AND current_marker = 1 AND version_status = 'APPROVED'
                """, Integer.class, fixture.termId());

        assertEquals(4, versionCount);
        assertEquals(6, retainedRows, "Rows from superseded snapshots are retained for audit and generation history.");
        assertEquals(1, currentCount);
    }

    @Test
    void rejectsDuplicateOrWrongYearAssignmentsWithoutChangingLatestVersion() {
        Fixture fixture = fixture();
        AllocationSnapshot first = allocationVersionService.addAssignment(
                fixture.termId(), 1, fixture.hodUserId(), new AllocationItem(fixture.divisionId(), fixture.subjectOneId(), 2));

        assertThrows(AllocationConflictException.class, () -> allocationVersionService.addAssignment(
                fixture.termId(), 1, fixture.hodUserId(), new AllocationItem(fixture.divisionId(), fixture.subjectOneId(), 2)));
        assertThrows(AllocationNotFoundException.class, () -> allocationVersionService.addAssignment(
                fixture.termId(), 1, fixture.hodUserId(), new AllocationItem(fixture.divisionId(), fixture.subjectYearTwoId(), 2)));

        AllocationSnapshot latest = allocationVersionService.latestApproved(fixture.termId(), 1).orElseThrow();
        assertEquals(first.versionId(), latest.versionId());
        assertEquals(1, latest.versionNo());
    }

    @Test
    void serializesConcurrentChangesAndDoesNotReuseVersionNumbers() throws Exception {
        Fixture fixture = fixture();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return allocationVersionService.addAssignment(fixture.termId(), 1, fixture.hodUserId(),
                        new AllocationItem(fixture.divisionId(), fixture.subjectOneId(), 2));
            });
            var second = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return allocationVersionService.addAssignment(fixture.termId(), 1, fixture.hodUserId(),
                        new AllocationItem(fixture.divisionId(), fixture.subjectTwoId(), 2));
            });

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            AllocationSnapshot firstResult = first.get(30, TimeUnit.SECONDS);
            AllocationSnapshot secondResult = second.get(30, TimeUnit.SECONDS);
            assertEquals(Set.of(1, 2), Set.of(firstResult.versionNo(), secondResult.versionNo()));
        }

        AllocationSnapshot latest = allocationVersionService.latestApproved(fixture.termId(), 1).orElseThrow();
        assertEquals(2, latest.versionNo());
        assertEquals(2, latest.assignments().size());
    }

    private Fixture fixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        long departmentId = insert("INSERT INTO department (department_code, name) VALUES (?, ?)", "T" + suffix, "Test Department");
        long termId = insert("""
                INSERT INTO semester_term (department_id, term_code, academic_year, semester_no)
                VALUES (?, ?, 'TEST', 1)
                """, departmentId, "TERM" + suffix);
        long hodUserId = insert("""
                INSERT INTO app_user (department_id, username, password_hash, user_role)
                VALUES (?, ?, 'test-hash-only', 'ADMIN_HOD')
                """, departmentId, "hod" + suffix);
        long divisionId = insert("""
                INSERT INTO division (department_id, year_no, division_code, strength)
                VALUES (?, 1, ?, 24)
                """, departmentId, "DIV" + suffix);
        long subjectOneId = insert("""
                INSERT INTO subject (department_id, subject_code, name, year_no, subject_type)
                VALUES (?, ?, 'Test Subject One', 1, 'THEORY')
                """, departmentId, "S1" + suffix);
        long subjectTwoId = insert("""
                INSERT INTO subject (department_id, subject_code, name, year_no, subject_type)
                VALUES (?, ?, 'Test Subject Two', 1, 'LAB')
                """, departmentId, "S2" + suffix);
        long subjectYearTwoId = insert("""
                INSERT INTO subject (department_id, subject_code, name, year_no, subject_type)
                VALUES (?, ?, 'Test Year Two Subject', 2, 'THEORY')
                """, departmentId, "S3" + suffix);
        jdbcTemplate.update("""
                INSERT INTO term_year_config (term_id, year_no, working_days_per_week, periods_per_day)
                VALUES (?, 1, 5, 7)
                """, termId);
        return new Fixture(termId, hodUserId, divisionId, subjectOneId, subjectTwoId, subjectYearTwoId);
    }

    private long insert(String sql, Object... arguments) {
        jdbcTemplate.update(sql, arguments);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private record Fixture(
            long termId, long hodUserId, long divisionId, long subjectOneId, long subjectTwoId, long subjectYearTwoId) {
    }
}
