-- Forward-only authentication migration. Existing accounts remain ACTIVE; every public registration starts pending.
ALTER TABLE app_user
    ADD COLUMN email VARCHAR(254) NULL AFTER username,
    ADD COLUMN account_status ENUM('ACTIVE','PENDING_HOD_APPROVAL','REJECTED','SUSPENDED') NOT NULL DEFAULT 'ACTIVE' AFTER enabled,
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE AFTER account_status,
    ADD COLUMN approved_by BIGINT NULL AFTER email_verified,
    ADD COLUMN rejected_by BIGINT NULL AFTER approved_by,
    ADD COLUMN decision_at TIMESTAMP(6) NULL AFTER rejected_by,
    ADD COLUMN rejection_reason VARCHAR(500) NULL AFTER decision_at,
    ADD COLUMN last_login_at TIMESTAMP(6) NULL AFTER rejection_reason,
    ADD CONSTRAINT uq_user_department_email UNIQUE (department_id, email),
    ADD CONSTRAINT fk_user_approved_by FOREIGN KEY (approved_by) REFERENCES app_user(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_user_rejected_by FOREIGN KEY (rejected_by) REFERENCES app_user(id) ON DELETE RESTRICT;

CREATE TABLE faculty_auth_challenge (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    faculty_id BIGINT NULL,
    username VARCHAR(80) NOT NULL,
    full_name VARCHAR(140) NOT NULL,
    email VARCHAR(254) NOT NULL,
    employee_id VARCHAR(30) NOT NULL,
    challenge_type ENUM('REGISTRATION','PASSWORD_RESET') NOT NULL,
    challenge_status ENUM('PENDING_EMAIL_VERIFICATION','EMAIL_VERIFIED','PENDING_HOD_APPROVAL','APPROVED','REJECTED','CONSUMED') NOT NULL,
    otp_hash VARCHAR(100) NOT NULL,
    otp_expires_at TIMESTAMP(6) NOT NULL,
    otp_attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
    resend_after TIMESTAMP(6) NOT NULL,
    verified_at TIMESTAMP(6) NULL,
    password_hash VARCHAR(100) NULL,
    user_id BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_fac_auth_department FOREIGN KEY (department_id) REFERENCES department(id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_auth_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_auth_user FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    INDEX ix_fac_auth_email (department_id,email,challenge_type,created_at),
    INDEX ix_fac_auth_pending (department_id,challenge_status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
