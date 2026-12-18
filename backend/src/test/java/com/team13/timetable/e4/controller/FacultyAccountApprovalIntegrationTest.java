package com.team13.timetable.e4.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team13.timetable.e4.security.ApiPrincipal;
import com.team13.timetable.e4.security.JwtTokenService;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FacultyAccountApprovalIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtTokenService tokens;
    @Autowired ObjectMapper json;

    private String departmentCode;
    private String email;
    private String employeeId;
    private String hodToken;
    private long hodId;
    private long facultyId;

    @BeforeEach
    void setUp() throws Exception {
        Path outbox=Path.of("target","faculty-auth-outbox");
        if(Files.isDirectory(outbox))try(var files=Files.list(outbox)){for(Path file:files.toList())Files.deleteIfExists(file);}
        String suffix=UUID.randomUUID().toString().replace("-","").substring(0,10).toUpperCase();
        departmentCode="F"+suffix;
        email="faculty."+suffix.toLowerCase()+"@kletech.ac.in";
        employeeId="EMP"+suffix;
        jdbc.update("INSERT INTO department(department_code,name) VALUES(?, 'Faculty approval test')",departmentCode);
        long departmentId=jdbc.queryForObject("SELECT id FROM department WHERE department_code=?",Long.class,departmentCode);
        jdbc.update("INSERT INTO app_user(department_id,username,password_hash,user_role,coordinator_subtype) VALUES(?, 'hod-approver',?,'ADMIN_HOD',NULL)",departmentId,passwords.encode("Hod-test-Password-1!"));
        hodId=jdbc.queryForObject("SELECT id FROM app_user WHERE department_id=? AND username='hod-approver'",Long.class,departmentId);
        jdbc.update("INSERT INTO faculty(department_id,faculty_code,display_name,email) VALUES(?,?,?,?)",departmentId,employeeId,"Asha Faculty",email);
        facultyId=jdbc.queryForObject("SELECT id FROM faculty WHERE department_id=? AND faculty_code=?",Long.class,departmentId,employeeId);
        hodToken=tokens.issue(new ApiPrincipal(hodId,departmentId,"hod-approver","ADMIN_HOD",null),3600);
    }

    @Test
    void emailVerificationLeavesRegistrationPendingUntilHodApprovesThenFacultyCanSignInByEmail() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\"new-faculty\",\"password\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isUnauthorized());

        String registration=mvc.perform(post("/api/auth/faculty/register").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"fullName\":\"Asha Faculty\",\"email\":\""+email+"\",\"username\":\"new-faculty\",\"employeeId\":\""+employeeId+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(registration).get("challengeId").asLong();
        String otp=latestOtp();

        String wrongOtp="000000".equals(otp)?"000001":"000000";
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+wrongOtp+"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+otp+"\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+otp+"\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/faculty/password").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"password\":\"Secure-faculty-Password-1!\",\"confirmPassword\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isOk());

        long pendingUserId=jdbc.queryForObject("SELECT id FROM app_user WHERE username='new-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",Long.class,departmentCode);
        long departmentId=jdbc.queryForObject("SELECT id FROM department WHERE department_code=?",Long.class,departmentCode);
        String pendingToken=tokens.issue(new ApiPrincipal(pendingUserId,departmentId,"new-faculty","FACULTY",null),3600);
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+pendingToken)).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\"new-faculty\",\"password\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+tokens.issue(new ApiPrincipal(999,1,"disabled","FACULTY",null),3600)))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/auth/faculty/approvals").header("Authorization","Bearer "+hodToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].email").value(email))
                .andExpect(jsonPath("$[0].masterEmployeeId").value(employeeId));
        mvc.perform(post("/api/auth/faculty/approvals/"+challengeId+"/decision").header("Authorization","Bearer "+hodToken)
                .contentType(APPLICATION_JSON).content("{\"approve\":true}"))
                .andExpect(status().isOk());

        var login=mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\""+email+"\",\"password\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode response=json.readTree(login.getResponse().getContentAsString());
        String facultyToken=response.get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+facultyToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("FACULTY"));
        mvc.perform(get("/api/auth/faculty/approvals").header("Authorization","Bearer "+facultyToken))
                .andExpect(status().isForbidden());
        jdbc.update("INSERT INTO app_user(department_id,username,password_hash,user_role,coordinator_subtype) VALUES((SELECT id FROM department WHERE department_code=?),'fy-reviewer',?,'COORDINATOR','FIRST_YEAR')",departmentCode,passwords.encode("Coordinator-test-Password-1!"));
        long coordinatorId=jdbc.queryForObject("SELECT id FROM app_user WHERE username='fy-reviewer' AND department_id=(SELECT id FROM department WHERE department_code=?)",Long.class,departmentCode);
        String coordinatorToken=tokens.issue(new ApiPrincipal(coordinatorId,jdbc.queryForObject("SELECT id FROM department WHERE department_code=?",Long.class,departmentCode),"fy-reviewer","COORDINATOR","FIRST_YEAR"),3600);
        mvc.perform(get("/api/auth/faculty/approvals").header("Authorization","Bearer "+coordinatorToken))
                .andExpect(status().isForbidden());
        org.junit.jupiter.api.Assertions.assertEquals("ACTIVE",jdbc.queryForObject("SELECT account_status FROM app_user WHERE username='new-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",String.class,departmentCode));
        org.junit.jupiter.api.Assertions.assertEquals(hodId,jdbc.queryForObject("SELECT approved_by FROM app_user WHERE username='new-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",Long.class,departmentCode));
        org.junit.jupiter.api.Assertions.assertEquals(facultyId,jdbc.queryForObject("SELECT id FROM faculty WHERE user_id=(SELECT id FROM app_user WHERE username='new-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?))",Long.class,departmentCode));
    }

    @Test
    void rejectionRequiresReasonRecordsReviewerAndKeepsAccountUnableToLogin() throws Exception {
        String registration=mvc.perform(post("/api/auth/faculty/register").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"fullName\":\"Asha Faculty\",\"email\":\""+email+"\",\"username\":\"rejected-faculty\",\"employeeId\":\""+employeeId+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(registration).get("challengeId").asLong();
        String otp=latestOtp();
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+otp+"\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/faculty/password").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"password\":\"Secure-faculty-Password-1!\",\"confirmPassword\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/faculty/approvals/"+challengeId+"/decision").header("Authorization","Bearer "+hodToken)
                .contentType(APPLICATION_JSON).content("{\"approve\":false,\"reason\":\"Master record needs correction.\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\"rejected-faculty\",\"password\":\"Secure-faculty-Password-1!\"}"))
                .andExpect(status().isUnauthorized());
        org.junit.jupiter.api.Assertions.assertEquals("REJECTED",jdbc.queryForObject("SELECT account_status FROM app_user WHERE username='rejected-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",String.class,departmentCode));
        org.junit.jupiter.api.Assertions.assertEquals(hodId,jdbc.queryForObject("SELECT rejected_by FROM app_user WHERE username='rejected-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",Long.class,departmentCode));
        org.junit.jupiter.api.Assertions.assertEquals("Master record needs correction.",jdbc.queryForObject("SELECT rejection_reason FROM app_user WHERE username='rejected-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",String.class,departmentCode));
        org.junit.jupiter.api.Assertions.assertNotNull(jdbc.queryForObject("SELECT decision_at FROM app_user WHERE username='rejected-faculty' AND department_id=(SELECT id FROM department WHERE department_code=?)",java.sql.Timestamp.class,departmentCode));
    }

    @Test
    void expiredRegistrationCodeCannotBeUsed() throws Exception {
        String registration=mvc.perform(post("/api/auth/faculty/register").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"fullName\":\"Asha Faculty\",\"email\":\""+email+"\",\"username\":\"expired-code-user\",\"employeeId\":\""+employeeId+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(registration).get("challengeId").asLong();
        String otp=latestOtp();
        jdbc.update("UPDATE faculty_auth_challenge SET otp_expires_at=DATE_SUB(CURRENT_TIMESTAMP(6),INTERVAL 1 SECOND) WHERE id=?",challengeId);
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+otp+"\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void otpResendHonorsCooldownAndInvalidatesPreviousCode() throws Exception {
        String registration=mvc.perform(post("/api/auth/faculty/register").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"fullName\":\"Asha Faculty\",\"email\":\""+email+"\",\"username\":\"resend-user\",\"employeeId\":\""+employeeId+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(registration).get("challengeId").asLong();
        String firstOtp=latestOtp();
        mvc.perform(post("/api/auth/faculty/resend-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+"}"))
                .andExpect(status().isConflict());
        jdbc.update("UPDATE faculty_auth_challenge SET resend_after=DATE_SUB(CURRENT_TIMESTAMP(6),INTERVAL 1 SECOND) WHERE id=?",challengeId);
        mvc.perform(post("/api/auth/faculty/resend-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+"}"))
                .andExpect(status().isOk());
        String secondOtp=latestOtp();
        org.junit.jupiter.api.Assertions.assertNotEquals(firstOtp,secondOtp);
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+firstOtp+"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+secondOtp+"\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void otpVerificationStopsAfterFiveIncorrectAttempts() throws Exception {
        String registration=mvc.perform(post("/api/auth/faculty/register").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"fullName\":\"Asha Faculty\",\"email\":\""+email+"\",\"username\":\"attempt-limit-user\",\"employeeId\":\""+employeeId+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(registration).get("challengeId").asLong();
        String realOtp=latestOtp();
        String wrongOtp="000000".equals(realOtp)?"000001":"000000";
        for(int attempt=0;attempt<5;attempt++) {
            mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                    .content("{\"challengeId\":"+challengeId+",\"otp\":\""+wrongOtp+"\"}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+realOtp+"\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void facultyPasswordResetUsesOtpAndDoesNotNeedAnotherHodDecision() throws Exception {
        long departmentId=jdbc.queryForObject("SELECT id FROM department WHERE department_code=?",Long.class,departmentCode);
        jdbc.update("INSERT INTO app_user(department_id,username,email,password_hash,user_role,coordinator_subtype) VALUES(?, 'existing-faculty',?,?,'FACULTY',NULL)",departmentId,email,passwords.encode("Original-faculty-Password-1!"));
        long userId=jdbc.queryForObject("SELECT id FROM app_user WHERE department_id=? AND username='existing-faculty'",Long.class,departmentId);
        jdbc.update("UPDATE faculty SET user_id=? WHERE id=?",userId,facultyId);
        String started=mvc.perform(post("/api/auth/faculty/forgot-password").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"email\":\""+email+"\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long challengeId=json.readTree(started).get("challengeId").asLong();
        String otp=latestOtp();
        mvc.perform(post("/api/auth/faculty/verify-otp").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"otp\":\""+otp+"\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/faculty/password").contentType(APPLICATION_JSON)
                .content("{\"challengeId\":"+challengeId+",\"password\":\"Changed-faculty-Password-2!\",\"confirmPassword\":\"Changed-faculty-Password-2!\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\""+email+"\",\"password\":\"Original-faculty-Password-1!\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content("{\"departmentCode\":\""+departmentCode+"\",\"username\":\""+email+"\",\"password\":\"Changed-faculty-Password-2!\"}"))
                .andExpect(status().isOk());
    }

    private String latestOtp() throws Exception {
        Path outbox=Path.of("target","faculty-auth-outbox");
        Path latest;
        try(var paths=Files.list(outbox)) { latest=paths.filter(p->p.getFileName().toString().endsWith(".txt")).max(Comparator.comparingLong(p->p.toFile().lastModified())).orElseThrow(); }
        var matcher=Pattern.compile("code is ([0-9]{6})").matcher(Files.readString(latest));
        if(!matcher.find())throw new IllegalStateException("Development mail did not contain a code.");
        return matcher.group(1);
    }
}
