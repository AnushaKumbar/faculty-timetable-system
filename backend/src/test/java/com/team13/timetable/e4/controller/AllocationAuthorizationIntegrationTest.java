package com.team13.timetable.e4.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.security.JwtTokenService;
import com.team13.timetable.e1.model.AllocationItem;
import com.team13.timetable.e1.service.AllocationVersionService;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AllocationAuthorizationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenService tokens;
    @Autowired AllocationVersionService allocationService;
    @Autowired ObjectMapper objectMapper;

    private long departmentId;
    private long termId;
    private long hodId;
    private long coordinatorId;
    private long divisionId;
    private long subjectId;
    private String hodToken;
    private String coordinatorToken;
    private String allYearToken;
    private String departmentCode;
    private long facultyId;
    private long roomId;
    private final Map<Integer, Long> divisionIds = new HashMap<>();
    private final Map<Integer, Long> subjectIds = new HashMap<>();

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        departmentCode = "AUTH" + suffix;
        jdbc.update("INSERT INTO department (department_code, name) VALUES (?, 'Authorization Test')", departmentCode);
        departmentId = jdbc.queryForObject("SELECT id FROM department WHERE department_code=?", Long.class, departmentCode);
        jdbc.update("INSERT INTO semester_term (department_id, term_code, academic_year, semester_no) VALUES (?, ?, '2026-27', 1)", departmentId, "T" + suffix);
        termId = jdbc.queryForObject("SELECT id FROM semester_term WHERE department_id=? AND term_code=?", Long.class, departmentId, "T" + suffix);
        divisionIds.clear(); subjectIds.clear();
        for (int year=1; year<=4; year++) {
            jdbc.update("INSERT INTO term_year_config (term_id, year_no, working_days_per_week, periods_per_day) VALUES (?, ?, 5, 7)", termId, year);
            String divisionCode = "D" + year + suffix;
            String subjectCode = "S" + year + suffix;
            jdbc.update("INSERT INTO division (department_id, year_no, division_code, strength) VALUES (?, ?, ?, 30)", departmentId, year, divisionCode);
            divisionIds.put(year, jdbc.queryForObject("SELECT id FROM division WHERE department_id=? AND division_code=?", Long.class, departmentId, divisionCode));
            jdbc.update("INSERT INTO subject (department_id, subject_code, name, year_no, subject_type) VALUES (?, ?, ?, ?, 'THEORY')", departmentId, subjectCode, "Year " + year, year);
            subjectIds.put(year, jdbc.queryForObject("SELECT id FROM subject WHERE department_id=? AND subject_code=?", Long.class, departmentId, subjectCode));
        }
        divisionId = divisionIds.get(1);
        subjectId = subjectIds.get(1);
        jdbc.update("INSERT INTO faculty (department_id, faculty_code, display_name) VALUES (?, ?, 'Test Faculty')", departmentId, "F" + suffix);
        facultyId = jdbc.queryForObject("SELECT id FROM faculty WHERE department_id=? AND faculty_code=?", Long.class, departmentId, "F" + suffix);
        jdbc.update("INSERT INTO faculty_term_config (faculty_id, term_id, max_weekly_hours) VALUES (?, ?, 20)", facultyId, termId);
        jdbc.update("INSERT INTO room (department_id, room_code, name, room_type, capacity) VALUES (?, ?, 'Test Room', 'CLASSROOM', 40)", departmentId, "R" + suffix);
        roomId = jdbc.queryForObject("SELECT id FROM room WHERE department_id=? AND room_code=?", Long.class, departmentId, "R" + suffix);
        for (int year=1; year<=4; year++) jdbc.update("INSERT INTO faculty_subject_eligibility (faculty_id, subject_id) VALUES (?, ?)", facultyId, subjectIds.get(year));
        hodId = createUser("hod", "ADMIN_HOD", null);
        coordinatorId = createUser("fy-coordinator", "COORDINATOR", "FIRST_YEAR");
        long allYearId = createUser("all-coordinator", "COORDINATOR", "ALL_YEAR");
        hodToken = tokens.issue(new ApiPrincipal(hodId, departmentId, "hod", "ADMIN_HOD", null), 3600);
        coordinatorToken = tokens.issue(new ApiPrincipal(coordinatorId, departmentId, "fy-coordinator", "COORDINATOR", "FIRST_YEAR"), 3600);
        allYearToken = tokens.issue(new ApiPrincipal(allYearId, departmentId, "all-coordinator", "COORDINATOR", "ALL_YEAR"), 3600);
    }

    @Test
    void onlyHodCanMutateAndFirstYearCoordinatorCanReadOnlyYearOne() throws Exception {
        String writeUrl = "/api/hod/terms/" + termId + "/years/1/allocations";
        mvc.perform(post(writeUrl).header("Authorization", "Bearer " + hodToken)
                        .contentType("application/json").content("{\"divisionId\":" + divisionId + ",\"subjectId\":" + subjectId + ",\"weeklyHours\":3}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/years/1/allocations").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assignments[0].weeklyHours").value(3));

        mvc.perform(post(writeUrl).header("Authorization", "Bearer " + coordinatorToken)
                        .contentType("application/json").content("{\"divisionId\":" + divisionId + ",\"subjectId\":" + subjectId + ",\"weeklyHours\":4}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/years/2/allocations").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/years/2/generate").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isForbidden());
        allocationService.addAssignment(termId, 2, hodId, new AllocationItem(divisionIds.get(2), subjectIds.get(2), 2));
        mvc.perform(get("/api/years/2/allocations").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.yearNo").value(2));
        mvc.perform(get("/api/years/1/allocations").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void allocationApiRequiresAuthenticationAndHodScopeIsDepartmentBound() throws Exception {
        mvc.perform(get("/api/hod/terms/" + termId + "/years/1/allocations"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hod/terms/" + (termId + 999) + "/years/1/allocations")
                        .header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginIssuesBearerTokenAndLocksAfterFiveFailedPasswords() throws Exception {
        String valid = "{\"departmentCode\":\"" + departmentCode + "\",\"username\":\"hod\",\"password\":\"test-password\"}";
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
        String invalid = valid.replace("test-password", "wrong-password");
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isUnauthorized());
        }
        Integer locked = jdbc.queryForObject("SELECT locked FROM app_user WHERE id=?", Integer.class, hodId);
        org.junit.jupiter.api.Assertions.assertEquals(1, locked);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void generationUsesHodAllocationAndSubmittingLocksDraftUntilHodReopensIt() throws Exception {
        allocationService.addAssignment(termId, 1, hodId, new AllocationItem(divisionId, subjectId, 3));
        mvc.perform(post("/api/years/1/generate").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.outcome").value("FEASIBLE"))
                .andExpect(jsonPath("$.result.allocationVersionId").isNotEmpty());
        mvc.perform(post("/api/years/2/generate").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isConflict());
        String entriesJson = mvc.perform(get("/api/years/1/entries").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode entry = objectMapper.readTree(entriesJson).get(0);
        long entryId = entry.get("id").asLong();
        String validEdit = "{\"divisionId\":" + divisionId + ",\"subjectId\":" + subjectId + ",\"facultyId\":" + facultyId
                + ",\"roomId\":" + roomId + ",\"dayNo\":5,\"periodNo\":7}";
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/years/1/entries/" + entryId)
                        .param("termId", Long.toString(termId)).header("Authorization", "Bearer " + coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(validEdit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(5));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/years/1/entries/" + entryId)
                        .param("termId", Long.toString(termId)).header("Authorization", "Bearer " + coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(validEdit.replace(Long.toString(subjectId), Long.toString(subjectIds.get(2)))))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/years/1/submit").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        mvc.perform(post("/api/hod/terms/" + termId + "/years/1/reopen")
                        .header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REOPENED"));
    }

    @Test
    void sequentialFourYearSubmissionCombinedApprovalAndPublicationWorkThroughApi() throws Exception {
        submitAllYears();
        Integer facultySlotClashes = jdbc.queryForObject("""
                SELECT COUNT(*) FROM timetable_entry a
                JOIN year_timetable ya ON ya.id=a.year_timetable_id
                JOIN timetable_entry b ON a.faculty_id=b.faculty_id AND a.day_no=b.day_no AND a.period_no=b.period_no
                JOIN year_timetable yb ON yb.id=b.year_timetable_id
                WHERE ya.term_id=? AND yb.term_id=? AND ya.year_no<yb.year_no
                """, Integer.class, termId, termId);
        Integer roomSlotClashes = jdbc.queryForObject("""
                SELECT COUNT(*) FROM timetable_entry a
                JOIN year_timetable ya ON ya.id=a.year_timetable_id
                JOIN timetable_entry b ON a.room_id=b.room_id AND a.day_no=b.day_no AND a.period_no=b.period_no
                JOIN year_timetable yb ON yb.id=b.year_timetable_id
                WHERE ya.term_id=? AND yb.term_id=? AND ya.year_no<yb.year_no
                """, Integer.class, termId, termId);
        org.junit.jupiter.api.Assertions.assertEquals(0, facultySlotClashes);
        org.junit.jupiter.api.Assertions.assertEquals(0, roomSlotClashes);
        mvc.perform(post("/api/master/terms/" + termId + "/validate")
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
        mvc.perform(post("/api/master/terms/" + termId + "/review")
                        .header("Authorization", "Bearer " + hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"remarks\":\"Reviewed\",\"reopenYears\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(post("/api/master/terms/" + termId + "/publish")
                        .header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.versionNo").value(1));
    }

    @Test
    void rejectionReopensSelectedYearAndFlagsLaterSubmissionsForRevalidation() throws Exception {
        submitAllYears();
        mvc.perform(post("/api/master/terms/" + termId + "/validate")
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
        mvc.perform(post("/api/master/terms/" + termId + "/review")
                        .header("Authorization", "Bearer " + hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"remarks\":\"Update Year 2\",\"reopenYears\":[2]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/years/2/status").param("termId", Long.toString(termId)).header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REOPENED"));
        mvc.perform(get("/api/years/3/status").param("termId", Long.toString(termId)).header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVALIDATION_REQUIRED"));
        mvc.perform(get("/api/years/4/status").param("termId", Long.toString(termId)).header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVALIDATION_REQUIRED"));
    }

    @Test
    void reopenedYearAndFlaggedYearsMustBeRevalidatedAndResubmittedInOrder() throws Exception {
        submitAllYears();
        mvc.perform(post("/api/hod/terms/" + termId + "/years/1/reopen")
                        .header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REOPENED"));
        for (int year=1; year<=4; year++) {
            String coordinator = year == 1 ? coordinatorToken : allYearToken;
            if (year == 1) {
                mvc.perform(post("/api/years/1/generate").param("termId", Long.toString(termId))
                                .header("Authorization", "Bearer " + coordinator))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.result.outcome").value("FEASIBLE"));
                String entriesJson = mvc.perform(get("/api/years/1/entries").param("termId", Long.toString(termId))
                                .header("Authorization", "Bearer " + coordinator))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                JsonNode entry = objectMapper.readTree(entriesJson).get(0);
                String edit = "{\"divisionId\":" + entry.get("divisionId").asLong()
                        + ",\"subjectId\":" + entry.get("subjectId").asLong()
                        + ",\"facultyId\":" + entry.get("facultyId").asLong()
                        + ",\"roomId\":" + entry.get("roomId").asLong() + ",\"dayNo\":5,\"periodNo\":7}";
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/years/1/entries/" + entry.get("id").asLong())
                                .param("termId", Long.toString(termId)).header("Authorization", "Bearer " + coordinator)
                                .contentType(MediaType.APPLICATION_JSON).content(edit))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(5));
            } else {
                mvc.perform(post("/api/years/" + year + "/validate").param("termId", Long.toString(termId))
                                .header("Authorization", "Bearer " + coordinator))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
            }
            mvc.perform(post("/api/years/" + year + "/submit").param("termId", Long.toString(termId))
                            .header("Authorization", "Bearer " + coordinator))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        }
        mvc.perform(post("/api/master/terms/" + termId + "/validate")
                        .header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void hardViolationAddedAfterGenerationBlocksYearSubmission() throws Exception {
        allocationService.addAssignment(termId, 1, hodId, new AllocationItem(divisionId, subjectId, 3));
        mvc.perform(post("/api/years/1/generate").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.outcome").value("FEASIBLE"));
        long[] slot = jdbc.queryForObject("SELECT day_no,period_no FROM timetable_entry WHERE year_timetable_id=(SELECT id FROM year_timetable WHERE term_id=? AND year_no=1) LIMIT 1",
                (row,index)->new long[]{row.getLong(1),row.getLong(2)}, termId);
        jdbc.update("INSERT INTO faculty_availability(faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,?,?,'UNAVAILABLE')",
                facultyId,termId,slot[0],slot[1]);
        mvc.perform(post("/api/years/1/validate").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false));
        mvc.perform(post("/api/years/1/submit").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isConflict());
    }

    @Test
    void facultyCannotSeeDraftAndAfterPublicationSeesOnlyLinkedFacultySchedule() throws Exception {
        submitAllYears();
        long facultyUserId = createUser("faculty-viewer", "FACULTY", null);
        jdbc.update("UPDATE faculty SET user_id=? WHERE id=?", facultyUserId, facultyId);
        String facultyToken = tokens.issue(new ApiPrincipal(facultyUserId, departmentId, "faculty-viewer", "FACULTY", null), 3600);

        mvc.perform(get("/api/faculty/me/timetable").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(post("/api/master/terms/" + termId + "/validate").header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));
        mvc.perform(post("/api/master/terms/" + termId + "/review").header("Authorization", "Bearer " + hodToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVED\",\"remarks\":\"Reviewed\",\"reopenYears\":[]}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/master/terms/" + termId + "/publish").header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/faculty/me/timetable").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entries.length()").value(4))
                .andExpect(jsonPath("$.facultyCode").value("F" + departmentCode.substring(4)));
    }

    @Test
    void hardViolationInCombinedScheduleBlocksPublication() throws Exception {
        submitAllYears();
        long[] slot = jdbc.queryForObject("SELECT day_no,period_no FROM timetable_entry WHERE year_timetable_id=(SELECT id FROM year_timetable WHERE term_id=? AND year_no=1) LIMIT 1",
                (row,index)->new long[]{row.getLong(1),row.getLong(2)}, termId);
        jdbc.update("INSERT INTO faculty_availability(faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,?,?,'UNAVAILABLE')",
                facultyId,termId,slot[0],slot[1]);
        mvc.perform(post("/api/master/terms/" + termId + "/validate").header("Authorization", "Bearer " + allYearToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false));
        mvc.perform(post("/api/master/terms/" + termId + "/publish").header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isConflict());
    }

    private void submitAllYears() throws Exception {
        for (int year=1; year<=4; year++) {
            allocationService.addAssignment(termId, year, hodId,
                    new AllocationItem(divisionIds.get(year), subjectIds.get(year), 1));
        }
        for (int year=1; year<=4; year++) {
            String coordinator = year == 1 ? coordinatorToken : allYearToken;
            mvc.perform(post("/api/years/" + year + "/generate").param("termId", Long.toString(termId))
                            .header("Authorization", "Bearer " + coordinator))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.result.outcome").value("FEASIBLE"));
            mvc.perform(post("/api/years/" + year + "/submit").param("termId", Long.toString(termId))
                            .header("Authorization", "Bearer " + coordinator))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        }
    }

    private long createUser(String username, String role, String subtype) {
        jdbc.update("INSERT INTO app_user (department_id, username, password_hash, user_role, coordinator_subtype) VALUES (?, ?, ?, ?, ?)",
                departmentId, username, encoder.encode("test-password"), role, subtype);
        return jdbc.queryForObject("SELECT id FROM app_user WHERE department_id=? AND username=?", Long.class, departmentId, username);
    }
}
