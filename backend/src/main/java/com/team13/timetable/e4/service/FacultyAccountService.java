package com.team13.timetable.e4.service;

import com.team13.timetable.common.dto.FacultyPasswordRequest;
import com.team13.timetable.common.dto.FacultyRegistrationRequest;
import com.team13.timetable.common.dto.FacultyPasswordResetRequest;
import com.team13.timetable.common.dto.OtpVerificationRequest;
import com.team13.timetable.e4.security.ApiPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;

@Service
public class FacultyAccountService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int OTP_LIFETIME_MINUTES = 10;
    private static final int OTP_RESEND_SECONDS = 60;
    private static final int OTP_MAX_ATTEMPTS = 5;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final FacultyAccountMailService mail;

    public FacultyAccountService(JdbcTemplate jdbc, PasswordEncoder passwords, FacultyAccountMailService mail) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.mail = mail;
    }

    @Transactional
    public Map<String, Object> register(FacultyRegistrationRequest request) {
        String email = normalize(request.email());
        String name = normalize(request.fullName());
        String username = request.username().trim();
        String employeeId = request.employeeId().trim();
        Long departmentId = departmentId(request.departmentCode());
        if (departmentId == null) throw new IllegalArgumentException("Registration details do not match an eligible faculty record.");
        List<Long> masters = jdbc.query("""
                SELECT id FROM faculty WHERE department_id=? AND active=TRUE AND LOWER(TRIM(faculty_code))=?
                  AND LOWER(TRIM(email))=? AND LOWER(TRIM(display_name))=? FOR UPDATE
                """, (row, index) -> row.getLong(1), departmentId, employeeId.toLowerCase(), email, name);
        if (masters.size() != 1) throw new IllegalArgumentException("Registration details do not match an eligible faculty record.");
        Long facultyId = masters.getFirst();
        Integer linked = jdbc.queryForObject("SELECT COUNT(*) FROM faculty WHERE id=? AND user_id IS NOT NULL", Integer.class, facultyId);
        Integer duplicateUsername = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE department_id=? AND LOWER(username)=LOWER(?)", Integer.class, departmentId, username);
        Integer duplicateEmail = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE department_id=? AND LOWER(email)=LOWER(?)", Integer.class, departmentId, email);
        if (linked > 0 || duplicateUsername > 0 || duplicateEmail > 0) throw new IllegalArgumentException("This faculty record already has an account or the requested username is unavailable.");
        Integer recent = jdbc.queryForObject("SELECT COUNT(*) FROM faculty_auth_challenge WHERE department_id=? AND email=? AND challenge_type='REGISTRATION' AND created_at > DATE_SUB(CURRENT_TIMESTAMP(6), INTERVAL 60 SECOND)", Integer.class, departmentId, email);
        if (recent != null && recent > 0) throw new IllegalStateException("Please wait before requesting another verification email.");
        jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='CONSUMED' WHERE department_id=? AND email=? AND challenge_type='REGISTRATION' AND challenge_status IN ('PENDING_EMAIL_VERIFICATION','EMAIL_VERIFIED')", departmentId, email);
        String otp = newOtp();
        jdbc.update("""
                INSERT INTO faculty_auth_challenge(department_id,faculty_id,username,full_name,email,employee_id,challenge_type,challenge_status,otp_hash,otp_expires_at,resend_after)
                VALUES(?,?,?,?,?,?,'REGISTRATION','PENDING_EMAIL_VERIFICATION',?,DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 10 MINUTE),DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 60 SECOND))
                """, departmentId, facultyId, username, name, email, employeeId, passwords.encode(otp));
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        mail.send(email, "Faculty account verification", "Your KLE Technological University verification code is " + otp + ". It expires in 10 minutes and can be used once.");
        return Map.of("challengeId", id, "message", "If the details match an eligible faculty record, a verification code has been sent.");
    }

    @Transactional
    public Map<String, Object> startPasswordReset(FacultyPasswordResetRequest request) {
        Long departmentId = departmentId(request.departmentCode());
        String email = normalize(request.email());
        if (departmentId == null) return Map.of("message", "If the account is eligible, a verification code has been sent.");
        List<FacultyAccount> users = jdbc.query("""
                SELECT u.id,u.username,f.id AS faculty_id,f.display_name FROM app_user u JOIN faculty f ON f.user_id=u.id
                WHERE u.department_id=? AND LOWER(u.email)=? AND u.user_role='FACULTY' AND u.account_status='ACTIVE' AND u.enabled=TRUE
                """, (row,index)->new FacultyAccount(row.getLong(1),row.getString(2),row.getLong(3),row.getString(4)), departmentId, email);
        if (users.isEmpty()) return Map.of("message", "If the account is eligible, a verification code has been sent.");
        Integer recent=jdbc.queryForObject("SELECT COUNT(*) FROM faculty_auth_challenge WHERE department_id=? AND email=? AND challenge_type='PASSWORD_RESET' AND created_at > DATE_SUB(CURRENT_TIMESTAMP(6), INTERVAL 60 SECOND)",Integer.class,departmentId,email);
        if(recent!=null&&recent>0)return Map.of("message","If the account is eligible, a verification code has been sent.");
        FacultyAccount account=users.getFirst(); String otp=newOtp();
        jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='CONSUMED' WHERE department_id=? AND email=? AND challenge_type='PASSWORD_RESET' AND challenge_status IN ('PENDING_EMAIL_VERIFICATION','EMAIL_VERIFIED')",departmentId,email);
        jdbc.update("""
                INSERT INTO faculty_auth_challenge(department_id,faculty_id,username,full_name,email,employee_id,challenge_type,challenge_status,otp_hash,otp_expires_at,resend_after,user_id)
                VALUES(?,?,?,?,?,(SELECT faculty_code FROM faculty WHERE id=?),'PASSWORD_RESET','PENDING_EMAIL_VERIFICATION',?,DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 10 MINUTE),DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 60 SECOND),?)""",
                departmentId,account.facultyId(),account.username(),account.fullName(),email,account.facultyId(),passwords.encode(otp),account.userId());
        Long challengeId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        mail.send(email,"Faculty password reset","Your password reset code is "+otp+". It expires in 10 minutes and can be used once.");
        return Map.of("challengeId",challengeId,"message","If the account is eligible, a verification code has been sent.");
    }

    @Transactional
    public Map<String,Object> resend(long challengeId) {
        List<Challenge> rows=jdbc.query("SELECT id,email,challenge_type,challenge_status,resend_after,otp_attempts,(resend_after<=CURRENT_TIMESTAMP(6)) AS resend_allowed FROM faculty_auth_challenge WHERE id=? FOR UPDATE",
                (r,i)->new Challenge(r.getLong(1),0,null,null,r.getString(2),r.getString(3),r.getString(4),null,false,r.getInt(6),null,r.getBoolean(7)),challengeId);
        if(rows.isEmpty())throw new IllegalArgumentException("Verification request is unavailable.");
        Challenge c=rows.getFirst();
        if(!"PENDING_EMAIL_VERIFICATION".equals(c.status())||c.attempts()>=OTP_MAX_ATTEMPTS)throw new IllegalStateException("This verification request cannot be resent.");
        if(!c.resendAllowed())throw new IllegalStateException("Please wait before requesting another verification code.");
        String otp=newOtp();
        jdbc.update("UPDATE faculty_auth_challenge SET otp_hash=?,otp_expires_at=DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 10 MINUTE),resend_after=DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 60 SECOND),otp_attempts=0 WHERE id=?",passwords.encode(otp),challengeId);
        String subject="PASSWORD_RESET".equals(c.type())?"Faculty password reset":"Faculty account verification";
        mail.send(c.email(),subject,"Your verification code is "+otp+". It expires in 10 minutes and can be used once.");
        return Map.of("message","A new verification code has been sent.");
    }

    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public Map<String,Object> verify(OtpVerificationRequest request) {
        Challenge c=challenge(request.challengeId());
        if(!"PENDING_EMAIL_VERIFICATION".equals(c.status()))throw new IllegalStateException("This verification code is no longer valid.");
        if(!c.otpValid())throw new IllegalStateException("This verification code has expired.");
        if(c.attempts()>=OTP_MAX_ATTEMPTS)throw new IllegalStateException("Too many incorrect attempts. Request a new code later.");
        if(!passwords.matches(request.otp(),c.otpHash())) {
            jdbc.update("UPDATE faculty_auth_challenge SET otp_attempts=otp_attempts+1 WHERE id=?",c.id());
            throw new IllegalArgumentException("The verification code is incorrect.");
        }
        jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='EMAIL_VERIFIED',verified_at=CURRENT_TIMESTAMP(6) WHERE id=?",c.id());
        return Map.of("message","Email verified. Create a password to submit the account for HOD approval.");
    }

    @Transactional
    public Map<String,Object> createPassword(FacultyPasswordRequest request) {
        if(!request.password().equals(request.confirmPassword()))throw new IllegalArgumentException("The passwords do not match.");
        Challenge c=challenge(request.challengeId());
        if(!"EMAIL_VERIFIED".equals(c.status()))throw new IllegalStateException("Verify the email code before creating a password.");
        if("REGISTRATION".equals(c.type())) {
            Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE department_id=? AND (LOWER(username)=LOWER(?) OR LOWER(email)=LOWER(?))",Integer.class,c.departmentId(),c.username(),c.email());
            if(exists!=null&&exists>0)throw new IllegalStateException("The account details are no longer available. Contact the department administrator.");
            jdbc.update("INSERT INTO app_user(department_id,username,email,password_hash,user_role,coordinator_subtype,enabled,account_status,email_verified) VALUES(?,?,?,?,'FACULTY',NULL,FALSE,'PENDING_HOD_APPROVAL',TRUE)",c.departmentId(),c.username(),c.email(),passwords.encode(request.password()));
            Long userId=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='PENDING_HOD_APPROVAL',user_id=? WHERE id=?",userId,c.id());
            return Map.of("message","Account submitted for HOD approval. You can sign in after approval.");
        }
        if("PASSWORD_RESET".equals(c.type())&&c.userId()!=null) {
            jdbc.update("UPDATE app_user SET password_hash=?,failed_login_count=0,locked=FALSE WHERE id=? AND account_status='ACTIVE'",passwords.encode(request.password()),c.userId());
            jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='CONSUMED' WHERE id=?",c.id());
            return Map.of("message","Password updated. You can now sign in.");
        }
        throw new IllegalStateException("This verification request cannot create a password.");
    }

    public List<Map<String,Object>> pendingApprovals(ApiPrincipal actor) {
        return jdbc.queryForList("""
                SELECT c.id AS registrationId,c.full_name AS fullName,c.employee_id AS employeeId,c.email,c.username,c.created_at AS registeredAt,
                c.challenge_status AS approvalStatus,(c.verified_at IS NOT NULL) AS emailVerified,f.id AS facultyId,f.faculty_code AS masterEmployeeId,
                f.display_name AS masterName,f.email AS masterEmail FROM faculty_auth_challenge c JOIN faculty f ON f.id=c.faculty_id
                WHERE c.department_id=? AND c.challenge_type='REGISTRATION' AND c.challenge_status='PENDING_HOD_APPROVAL' ORDER BY c.created_at""",actor.departmentId());
    }

    @Transactional
    public void decide(ApiPrincipal actor,long challengeId,boolean approve,String reason) {
        Challenge c=challenge(challengeId);
        if(!"PENDING_HOD_APPROVAL".equals(c.status())||!"REGISTRATION".equals(c.type())||c.departmentId()!=actor.departmentId()||c.userId()==null||c.facultyId()==null)
            throw new IllegalStateException("Registration is not awaiting a decision.");
        if(approve) {
            int changed=jdbc.update("UPDATE app_user SET account_status='ACTIVE',enabled=TRUE,approved_by=?,rejected_by=NULL,decision_at=CURRENT_TIMESTAMP(6),rejection_reason=NULL WHERE id=? AND account_status='PENDING_HOD_APPROVAL'",actor.userId(),c.userId());
            if(changed!=1)throw new IllegalStateException("Registration is not awaiting a decision.");
            int linked=jdbc.update("UPDATE faculty SET user_id=? WHERE id=? AND department_id=? AND user_id IS NULL",c.userId(),c.facultyId(),actor.departmentId());
            if(linked!=1)throw new IllegalStateException("The faculty master record is already linked to an account.");
            jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='APPROVED' WHERE id=?",c.id());
            mail.send(c.email(),"Faculty account approved","Your faculty account has been approved. You can now sign in to the Faculty Timetable Scheduling System.");
        } else {
            if(reason==null||reason.isBlank()||reason.trim().length()>500)throw new IllegalArgumentException("A rejection reason of at most 500 characters is required.");
            int changed=jdbc.update("UPDATE app_user SET account_status='REJECTED',enabled=FALSE,rejected_by=?,approved_by=NULL,decision_at=CURRENT_TIMESTAMP(6),rejection_reason=? WHERE id=? AND account_status='PENDING_HOD_APPROVAL'",actor.userId(),reason.trim(),c.userId());
            if(changed!=1)throw new IllegalStateException("Registration is not awaiting a decision.");
            jdbc.update("UPDATE faculty_auth_challenge SET challenge_status='REJECTED' WHERE id=?",c.id());
            mail.send(c.email(),"Faculty account registration update","Your faculty account registration was not approved. Reason: "+reason.trim());
        }
    }

    private Challenge challenge(long id) {
        List<Challenge> rows=jdbc.query("SELECT id,department_id,faculty_id,username,email,challenge_type,challenge_status,otp_hash,(otp_expires_at>CURRENT_TIMESTAMP(6)) AS otp_valid,otp_attempts,user_id,(resend_after<=CURRENT_TIMESTAMP(6)) AS resend_allowed FROM faculty_auth_challenge WHERE id=? FOR UPDATE",
                (r,i)->new Challenge(r.getLong("id"),r.getLong("department_id"),(Long)r.getObject("faculty_id"),r.getString("username"),r.getString("email"),r.getString("challenge_type"),r.getString("challenge_status"),r.getString("otp_hash"),r.getBoolean("otp_valid"),r.getInt("otp_attempts"),(Long)r.getObject("user_id"),r.getBoolean("resend_allowed")),id);
        if(rows.isEmpty())throw new IllegalArgumentException("Verification request is unavailable."); return rows.getFirst();
    }
    private Long departmentId(String code) { List<Long> ids=jdbc.query("SELECT id FROM department WHERE department_code=?",(r,i)->r.getLong(1),code.trim()); return ids.isEmpty()?null:ids.getFirst(); }
    private static String normalize(String value){return value.trim().toLowerCase();}
    private static String newOtp(){return "%06d".formatted(RANDOM.nextInt(1_000_000));}
    private record Challenge(long id,long departmentId,Long facultyId,String username,String email,String type,String status,String otpHash,boolean otpValid,int attempts,Long userId,boolean resendAllowed){}
    private record FacultyAccount(long userId,String username,long facultyId,String fullName){}
}
