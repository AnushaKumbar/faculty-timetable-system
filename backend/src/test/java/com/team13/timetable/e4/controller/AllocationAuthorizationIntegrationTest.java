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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    private long facultyUserId;
    private String facultyToken;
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
        facultyUserId = createUser("faculty", "FACULTY", null);
        jdbc.update("UPDATE faculty SET user_id=? WHERE id=?",facultyUserId,facultyId);
        coordinatorId = createUser("fy-coordinator", "COORDINATOR", "FIRST_YEAR");
        long allYearId = createUser("all-coordinator", "COORDINATOR", "ALL_YEAR");
        hodToken = tokens.issue(new ApiPrincipal(hodId, departmentId, "hod", "ADMIN_HOD", null), 3600);
        coordinatorToken = tokens.issue(new ApiPrincipal(coordinatorId, departmentId, "fy-coordinator", "COORDINATOR", "FIRST_YEAR"), 3600);
        allYearToken = tokens.issue(new ApiPrincipal(allYearId, departmentId, "all-coordinator", "COORDINATOR", "ALL_YEAR"), 3600);
        facultyToken = tokens.issue(new ApiPrincipal(facultyUserId,departmentId,"faculty","FACULTY",null),3600);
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
    void hodDirectoryIsScopedAndMutationsAreAudited() throws Exception {
        mvc.perform(get("/api/hod/directory/faculty").header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/hod/directory/faculty").header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isForbidden());

        String create = "{\"facultyCode\":\"NEW" + departmentCode + "\",\"displayName\":\"Directory Test Faculty\"}";
        String response = mvc.perform(post("/api/hod/directory/faculty").header("Authorization", "Bearer " + hodToken)
                        .contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        long createdId = objectMapper.readTree(response).get("id").asLong();
        mvc.perform(put("/api/hod/directory/faculty/" + createdId + "/active")
                        .header("Authorization", "Bearer " + hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());
        Integer active = jdbc.queryForObject("SELECT active FROM faculty WHERE id=? AND department_id=?", Integer.class, createdId, departmentId);
        org.junit.jupiter.api.Assertions.assertEquals(0, active);
        Integer auditCount = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE actor_user_id=? AND entity_type='FACULTY' AND entity_id=?", Integer.class, hodId, Long.toString(createdId));
        org.junit.jupiter.api.Assertions.assertEquals(2, auditCount);
    }

    @Test
    void hodCanCreateSubjectDivisionAndRoomDirectoryRecords() throws Exception {
        mvc.perform(post("/api/hod/directory/subjects").header("Authorization","Bearer "+hodToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subjectCode\":\"NEW"+departmentCode+"\",\"name\":\"New Directory Subject\",\"yearNo\":1,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subjectType").value("THEORY"));
        mvc.perform(post("/api/hod/directory/divisions").header("Authorization","Bearer "+hodToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"divisionCode\":\"NEW"+departmentCode+"\",\"yearNo\":1,\"strength\":45}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.strength").value(45));
        mvc.perform(post("/api/hod/directory/rooms").header("Authorization","Bearer "+hodToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roomCode\":\"NEW"+departmentCode+"\",\"name\":\"New Lab\",\"roomType\":\"LAB\",\"capacity\":32}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.roomType").value("LAB"));
    }

    @Test
    void assignmentOptionsAreRestrictedToCoordinatorYear() throws Exception {
        mvc.perform(get("/api/years/1/assignment-options").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.divisions[0].id").value(divisionIds.get(1)));
        mvc.perform(get("/api/years/2/assignment-options").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void hodHistoryIsDepartmentProtected() throws Exception {
        mvc.perform(get("/api/hod/terms/" + termId + "/history").header("Authorization", "Bearer " + hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versions").isArray()).andExpect(jsonPath("$.audit").isArray());
        mvc.perform(get("/api/hod/terms/" + termId + "/history").header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void hodDashboardReadsDepartmentCountsAndRejectsCoordinators() throws Exception {
        mvc.perform(get("/api/hod/dashboard").param("termId",Long.toString(termId)).header("Authorization","Bearer "+hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.facultyCount").value(1))
                .andExpect(jsonPath("$.divisionCount").value(4)).andExpect(jsonPath("$.allocationsByYear").isArray());
        mvc.perform(get("/api/hod/dashboard").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void facultyCanSaveOnlyCalendarBoundAvailabilityForTheirOwnAccount() throws Exception {
        mvc.perform(put("/api/faculty/me/availability").param("termId",Long.toString(termId))
                        .header("Authorization","Bearer "+facultyToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayNo\":2,\"periodNo\":3,\"availabilityType\":\"PREFERRED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.availabilityType").value("PREFERRED"));
        mvc.perform(get("/api/faculty/me/availability").param("termId",Long.toString(termId))
                        .header("Authorization","Bearer "+facultyToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].dayNo").value(2));
        mvc.perform(put("/api/faculty/me/availability").param("termId",Long.toString(termId))
                        .header("Authorization","Bearer "+facultyToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayNo\":6,\"periodNo\":3,\"availabilityType\":\"UNAVAILABLE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void hodCanManageSharedTermCalendarAndBreaksButCoordinatorsCannot() throws Exception {
        String url="/api/hod/terms/"+termId+"/calendar";
        mvc.perform(get(url).header("Authorization","Bearer "+hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.years[0].workingDaysPerWeek").value(5));
        mvc.perform(get(url).header("Authorization","Bearer "+coordinatorToken)).andExpect(status().isForbidden());
        jdbc.update("INSERT INTO faculty_availability(faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,5,7,'PREFERRED')",facultyId,termId);
        mvc.perform(put(url).header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workingDaysPerWeek\":4,\"periodsPerDay\":6,\"generationTimeoutSeconds\":90}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/faculty/me/availability").param("termId",Long.toString(termId)).param("dayNo","5").param("periodNo","7")
                        .header("Authorization","Bearer "+facultyToken)).andExpect(status().isNoContent());
        jdbc.update("INSERT INTO year_timetable(term_id,year_no,status) VALUES (?,1,'SUBMITTED')",termId);
        jdbc.update("INSERT INTO master_timetable(term_id,status) VALUES (?,'PUBLISHED')",termId);
        mvc.perform(put(url).header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workingDaysPerWeek\":4,\"periodsPerDay\":6,\"generationTimeoutSeconds\":90}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.years[3].workingDaysPerWeek").value(4))
                .andExpect(jsonPath("$.years[0].periodsPerDay").value(6));
        org.junit.jupiter.api.Assertions.assertEquals("REVALIDATION_REQUIRED",jdbc.queryForObject("SELECT status FROM year_timetable WHERE term_id=? AND year_no=1",String.class,termId));
        org.junit.jupiter.api.Assertions.assertEquals("VALIDATION_FAILED",jdbc.queryForObject("SELECT status FROM master_timetable WHERE term_id=?",String.class,termId));
        mvc.perform(put(url).header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workingDaysPerWeek\":8,\"periodsPerDay\":6,\"generationTimeoutSeconds\":90}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url+"/period-times/1").header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startTime\":\"08:00\",\"endTime\":\"08:50\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.periodTimes[0].startTime").value("08:00"));
        mvc.perform(put(url+"/period-times/2").header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startTime\":\"08:40\",\"endTime\":\"09:30\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url+"/period-times/2").header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startTime\":\"09:00\",\"endTime\":\"09:50\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.periodTimes.length()").value(2));
        mvc.perform(put(url+"/period-times/1").header("Authorization","Bearer "+coordinatorToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startTime\":\"08:00\",\"endTime\":\"08:50\"}"))
                .andExpect(status().isForbidden());
        String breakUrl=url+"/breaks";
        mvc.perform(post(breakUrl).header("Authorization","Bearer "+hodToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayNo\":2,\"periodNo\":3,\"label\":\"Lunch\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nonTeachingPeriods[0].label").value("Lunch"));
        mvc.perform(delete(breakUrl+"/2/3").header("Authorization","Bearer "+hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nonTeachingPeriods").isEmpty());
    }

    @Test
    void facultyCanRemoveTheirOwnAvailabilityPreference() throws Exception {
        mvc.perform(put("/api/faculty/me/availability").param("termId",Long.toString(termId))
                        .header("Authorization","Bearer "+facultyToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayNo\":2,\"periodNo\":3,\"availabilityType\":\"UNAVAILABLE\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/faculty/me/availability").param("termId",Long.toString(termId)).param("dayNo","2").param("periodNo","3")
                        .header("Authorization","Bearer "+facultyToken)).andExpect(status().isNoContent());
        mvc.perform(get("/api/faculty/me/availability").param("termId",Long.toString(termId)).header("Authorization","Bearer "+facultyToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void resourceReportUsesDepartmentDataAndCoordinatorYearScope() throws Exception {
        jdbc.update("INSERT INTO year_timetable(term_id,year_no,status) VALUES (?,1,'IN_PROGRESS')",termId);
        long yearTimetableId=jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=1",Long.class,termId);
        jdbc.update("INSERT INTO timetable_entry(year_timetable_id,division_id,subject_id,faculty_id,room_id,day_no,period_no) VALUES (?,?,?,?,?,1,1)",
                yearTimetableId,divisionIds.get(1),subjectIds.get(1),facultyId,roomId);
        jdbc.update("INSERT INTO faculty_availability(faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,2,3,'PREFERRED')",facultyId,termId);
        String expectedSubjectCode=jdbc.queryForObject("SELECT subject_code FROM subject WHERE id=?",String.class,subjectIds.get(1));
        mvc.perform(get("/api/years/1/resources").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.timetableStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.faculty[0].assignedPeriods").value(1)).andExpect(jsonPath("$.rooms[0].assignedPeriods").value(1))
                .andExpect(jsonPath("$.roomSlots[0].subjectCode").value(expectedSubjectCode))
                .andExpect(jsonPath("$.facultyAvailability[0].availabilityType").value("PREFERRED"));
        mvc.perform(get("/api/years/2/resources").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void coordinatorCanAssignAnEmptyCellOnlyAfterE3AcceptsIt() throws Exception {
        allocationService.addAssignment(termId, 1, hodId, new AllocationItem(divisionIds.get(1), subjectIds.get(1), 3));
        mvc.perform(get("/api/years/1/grid-options").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.divisions[0].id").value(divisionIds.get(1)))
                .andExpect(jsonPath("$.faculty[0].name").value("Test Faculty"))
                .andExpect(jsonPath("$.faculty[0].maxWeeklyHours").value(20))
                .andExpect(jsonPath("$.faculty[0].assignedPeriods").value(0));
        mvc.perform(get("/api/years/1/grid-options").param("termId",Long.toString(termId)).header("Authorization","Bearer "+facultyToken))
                .andExpect(status().isForbidden());
        String body = "{\"divisionId\":" + divisionIds.get(1) + ",\"subjectId\":" + subjectIds.get(1)
                + ",\"facultyId\":" + facultyId + ",\"roomId\":" + roomId + ",\"dayNo\":1,\"periodNo\":1,\"consecutivePeriods\":1}";
        long entryId;
        mvc.perform(post("/api/years/1/entries").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(1)).andExpect(jsonPath("$.periodNo").value(1));
        entryId=jdbc.queryForObject("SELECT id FROM timetable_entry WHERE year_timetable_id=(SELECT id FROM year_timetable WHERE term_id=? AND year_no=1)",Long.class,termId);
        mvc.perform(post("/api/years/1/validate").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false));
        mvc.perform(post("/api/years/1/entries").param("termId", Long.toString(termId))
                        .header("Authorization", "Bearer " + coordinatorToken).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/years/1/entries/"+entryId).param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM timetable_entry WHERE id=?",Integer.class,entryId));
    }

    @Test
    void manualAssignmentPersistsAndClearsAnEntireConsecutiveSession() throws Exception {
        allocationService.addAssignment(termId,1,hodId,new AllocationItem(divisionIds.get(1),subjectIds.get(1),2));
        jdbc.update("UPDATE subject SET subject_type='LAB',required_room_type='LAB',required_consecutive_periods=2 WHERE id=?",subjectIds.get(1));
        jdbc.update("UPDATE room SET room_type='LAB' WHERE id=?",roomId);
        String body="{\"divisionId\":"+divisionIds.get(1)+",\"subjectId\":"+subjectIds.get(1)
                +",\"facultyId\":"+facultyId+",\"roomId\":"+roomId+",\"dayNo\":1,\"periodNo\":2,\"consecutivePeriods\":2}";
        mvc.perform(post("/api/years/1/entries").param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requiredConsecutivePeriods").value(2));
        java.util.List<Long> entryIds=jdbc.query("SELECT id FROM timetable_entry WHERE year_timetable_id=(SELECT id FROM year_timetable WHERE term_id=? AND year_no=1) ORDER BY period_no",
                (rs,i)->rs.getLong(1),termId);
        org.junit.jupiter.api.Assertions.assertEquals(2,entryIds.size());
        String editBody="{\"divisionId\":"+divisionIds.get(1)+",\"subjectId\":"+subjectIds.get(1)
                +",\"facultyId\":"+facultyId+",\"roomId\":"+roomId+",\"dayNo\":2,\"periodNo\":4,\"consecutivePeriods\":2}";
        mvc.perform(put("/api/years/1/entries/"+entryIds.getFirst()).param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(editBody))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(2)).andExpect(jsonPath("$.periodNo").value(4));
        entryIds=jdbc.query("SELECT id FROM timetable_entry WHERE year_timetable_id=(SELECT id FROM year_timetable WHERE term_id=? AND year_no=1) ORDER BY period_no",
                (rs,i)->rs.getLong(1),termId);
        org.junit.jupiter.api.Assertions.assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM timetable_entry WHERE year_timetable_id=? AND day_no=2 AND period_no BETWEEN 4 AND 5",Integer.class,
                jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=1",Long.class,termId)));
        mvc.perform(delete("/api/years/1/entries/"+entryIds.getFirst()).param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM timetable_entry WHERE id IN (?,?)",Integer.class,entryIds.get(0),entryIds.get(1)));
    }

    @Test
    void coordinatorEditOfSubmittedYearReopensItAndInvalidatesPublication() throws Exception {
        allocationService.addAssignment(termId,1,hodId,new AllocationItem(divisionId,subjectId,1));
        jdbc.update("INSERT INTO year_timetable(term_id,year_no,status,current_version_no) VALUES (?,1,'SUBMITTED',1)",termId);
        long yearTableId=jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=1",Long.class,termId);
        jdbc.update("INSERT INTO timetable_entry(year_timetable_id,division_id,subject_id,faculty_id,room_id,day_no,period_no) VALUES (?,?,?,?,?,1,1)",
                yearTableId,divisionId,subjectId,facultyId,roomId);
        for(int year=2;year<=4;year++)jdbc.update("INSERT INTO year_timetable(term_id,year_no,status,current_version_no) VALUES (?,?, 'SUBMITTED',1)",termId,year);
        jdbc.update("INSERT INTO master_timetable(term_id,status) VALUES (?,'PUBLISHED')",termId);
        long entryId=jdbc.queryForObject("SELECT id FROM timetable_entry WHERE year_timetable_id=?",Long.class,yearTableId);
        String editBody="{\"divisionId\":"+divisionId+",\"subjectId\":"+subjectId+",\"facultyId\":"+facultyId
                +",\"roomId\":"+roomId+",\"dayNo\":2,\"periodNo\":2,\"consecutivePeriods\":1}";

        mvc.perform(put("/api/years/1/entries/"+entryId).param("termId",Long.toString(termId)).header("Authorization","Bearer "+coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(editBody))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(2)).andExpect(jsonPath("$.periodNo").value(2));

        org.junit.jupiter.api.Assertions.assertEquals("IN_PROGRESS",jdbc.queryForObject("SELECT status FROM year_timetable WHERE id=?",String.class,yearTableId));
        org.junit.jupiter.api.Assertions.assertEquals("REVALIDATION_REQUIRED",jdbc.queryForObject("SELECT status FROM year_timetable WHERE term_id=? AND year_no=2",String.class,termId));
        org.junit.jupiter.api.Assertions.assertEquals("VALIDATION_FAILED",jdbc.queryForObject("SELECT status FROM master_timetable WHERE term_id=?",String.class,termId));
        org.junit.jupiter.api.Assertions.assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE department_id=? AND action='YEAR_REOPENED_BY_COORDINATOR'",Integer.class,departmentId));
    }

    @Test
    void hodResetClearsActiveTimetablesButPreservesSubmittedHistory() throws Exception {
        long firstYearTableId=0;
        for(int year=1;year<=4;year++){
            jdbc.update("INSERT INTO year_timetable(term_id,year_no,status,current_version_no) VALUES (?,?, 'SUBMITTED',1)",termId,year);
            long yearTableId=jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=?",Long.class,termId,year);
            if(year==1)firstYearTableId=yearTableId;
            jdbc.update("INSERT INTO timetable_entry(year_timetable_id,division_id,subject_id,faculty_id,room_id,day_no,period_no) VALUES (?,?,?,?,?,1,?)",
                    yearTableId,divisionIds.get(year),subjectIds.get(year),facultyId,roomId,year);
        }
        jdbc.update("INSERT INTO timetable_version(year_timetable_id,version_no,fingerprint,created_by) VALUES (?,1,?,?)",firstYearTableId,"a".repeat(64),hodId);
        long versionId=jdbc.queryForObject("SELECT id FROM timetable_version WHERE year_timetable_id=? AND version_no=1",Long.class,firstYearTableId);
        jdbc.update("INSERT INTO timetable_version_entry(timetable_version_id,division_id,subject_id,faculty_id,room_id,day_no,period_no) VALUES (?,?,?,?,?,1,1)",
                versionId,divisionIds.get(1),subjectIds.get(1),facultyId,roomId);
        jdbc.update("INSERT INTO master_timetable(term_id,status,current_version_no) VALUES (?,'PUBLISHED',1)",termId);

        mvc.perform(post("/api/hod/terms/"+termId+"/timetables/reset").header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/hod/terms/"+termId+"/timetables/reset").header("Authorization","Bearer "+hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slotsCleared").value(4))
                .andExpect(jsonPath("$.yearsReset").value(4)).andExpect(jsonPath("$.masterStatus").value("NOT_READY"));

        org.junit.jupiter.api.Assertions.assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM timetable_entry e JOIN year_timetable y ON y.id=e.year_timetable_id WHERE y.term_id=?",Integer.class,termId));
        org.junit.jupiter.api.Assertions.assertEquals(4,jdbc.queryForObject("SELECT COUNT(*) FROM year_timetable WHERE term_id=? AND status='IN_PROGRESS'",Integer.class,termId));
        org.junit.jupiter.api.Assertions.assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM timetable_version_entry WHERE timetable_version_id=?",Integer.class,versionId));
        org.junit.jupiter.api.Assertions.assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE department_id=? AND action='TERM_TIMETABLES_RESET'",Integer.class,departmentId));
    }

    @Test
    void assignmentOptionsShowFacultyAndRoomAvailabilityAtTheSelectedSlot() throws Exception {
        allocationService.addAssignment(termId,1,hodId,new AllocationItem(divisionIds.get(1),subjectIds.get(1),1));
        jdbc.update("INSERT INTO year_timetable(term_id,year_no,status) VALUES (?,1,'IN_PROGRESS')",termId);
        long yearTableId=jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=1",Long.class,termId);
        jdbc.update("INSERT INTO timetable_entry(year_timetable_id,division_id,subject_id,faculty_id,room_id,day_no,period_no) VALUES (?,?,?,?,?,2,3)",
                yearTableId,divisionIds.get(1),subjectIds.get(1),facultyId,roomId);
        jdbc.update("INSERT INTO faculty_availability(faculty_id,term_id,day_no,period_no,availability_type) VALUES (?,?,2,3,'UNAVAILABLE')",facultyId,termId);
        String divisionCode=jdbc.queryForObject("SELECT division_code FROM division WHERE id=?",String.class,divisionIds.get(1));
        String subjectCode=jdbc.queryForObject("SELECT subject_code FROM subject WHERE id=?",String.class,subjectIds.get(1));
        mvc.perform(get("/api/years/1/assignment-options").param("termId",Long.toString(termId)).param("dayNo","2").param("periodNo","3")
                        .header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.faculty[0].unavailable").value(true))
                .andExpect(jsonPath("$.faculty[0].assignedPeriods").value(1))
                .andExpect(jsonPath("$.rooms[0].occupiedBy").value("Year 1 · Division "+divisionCode+" · "+subjectCode));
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
    void generationUsesHodAllocationAndHodCanReopenSubmittedYear() throws Exception {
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
        long yearTimetableId = jdbc.queryForObject("SELECT id FROM year_timetable WHERE term_id=? AND year_no=1", Long.class, termId);
        java.util.Set<String> occupiedSlots = new java.util.HashSet<>(jdbc.query("SELECT day_no,period_no FROM timetable_entry WHERE year_timetable_id=? AND id<>?",
                (row,index)->row.getInt(1)+":"+row.getInt(2),yearTimetableId,entryId));
        int targetDay=1, targetPeriod=1;
        outer: for(int day=1;day<=5;day++) for(int period=1;period<=7;period++) if(!occupiedSlots.contains(day+":"+period)) { targetDay=day; targetPeriod=period; break outer; }
        String validEdit = "{\"divisionId\":" + divisionId + ",\"subjectId\":" + subjectId + ",\"facultyId\":" + facultyId
                + ",\"roomId\":" + roomId + ",\"dayNo\":"+targetDay+",\"periodNo\":"+targetPeriod+"}";
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/years/1/entries/" + entryId)
                        .param("termId", Long.toString(termId)).header("Authorization", "Bearer " + coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(validEdit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dayNo").value(targetDay))
                .andExpect(jsonPath("$.periodNo").value(targetPeriod));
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
