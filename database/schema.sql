-- Source of truth for the MySQL 8.x schema.
-- Tables intentionally retain old allocation/timetable versions; no application path deletes history.

CREATE TABLE IF NOT EXISTS department (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_code VARCHAR(20) NOT NULL,
    name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_department_code UNIQUE (department_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS semester_term (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    term_code VARCHAR(30) NOT NULL,
    academic_year VARCHAR(20) NOT NULL,
    semester_no TINYINT NOT NULL,
    starts_on DATE NULL,
    ends_on DATE NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_term_department_code UNIQUE (department_id, term_code),
    CONSTRAINT uq_term_department_year_sem UNIQUE (department_id, academic_year, semester_no),
    CONSTRAINT ck_term_semester CHECK (semester_no IN (1, 2)),
    CONSTRAINT ck_term_dates CHECK (starts_on IS NULL OR ends_on IS NULL OR starts_on <= ends_on),
    CONSTRAINT fk_term_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    INDEX ix_term_department (department_id, academic_year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    username VARCHAR(80) NOT NULL,
    email VARCHAR(254) NULL,
    password_hash VARCHAR(100) NOT NULL,
    user_role ENUM('ADMIN_HOD', 'COORDINATOR', 'FACULTY') NOT NULL,
    coordinator_subtype ENUM('FIRST_YEAR', 'ALL_YEAR') NULL,
    failed_login_count TINYINT UNSIGNED NOT NULL DEFAULT 0,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    account_status ENUM('ACTIVE','PENDING_HOD_APPROVAL','REJECTED','SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT TRUE,
    approved_by BIGINT NULL,
    rejected_by BIGINT NULL,
    decision_at TIMESTAMP(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    last_login_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_user_department_username UNIQUE (department_id, username),
    CONSTRAINT uq_user_department_email UNIQUE (department_id, email),
    CONSTRAINT ck_user_coordinator_subtype CHECK ((user_role = 'COORDINATOR') = (coordinator_subtype IS NOT NULL)),
    CONSTRAINT ck_user_failed_login CHECK (failed_login_count <= 5),
    CONSTRAINT fk_user_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    CONSTRAINT fk_user_approved_by FOREIGN KEY (approved_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_user_rejected_by FOREIGN KEY (rejected_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_user_department_role (department_id, user_role, coordinator_subtype)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS faculty (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    user_id BIGINT NULL,
    faculty_code VARCHAR(30) NOT NULL,
    display_name VARCHAR(140) NOT NULL,
    email VARCHAR(254) NULL,
    phone VARCHAR(30) NULL,
    designation VARCHAR(100) NULL,
    specialization VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uq_faculty_department_code UNIQUE (department_id, faculty_code),
    CONSTRAINT uq_faculty_user UNIQUE (user_id),
    CONSTRAINT uq_faculty_department_id UNIQUE (department_id, id),
    CONSTRAINT fk_faculty_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    CONSTRAINT fk_faculty_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_faculty_department_active (department_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS faculty_auth_challenge (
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
    user_id BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_fac_auth_department FOREIGN KEY (department_id) REFERENCES department(id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_auth_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_auth_user FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    INDEX ix_fac_auth_email (department_id,email,challenge_type,created_at),
    INDEX ix_fac_auth_pending (department_id,challenge_status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS faculty_term_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    faculty_id BIGINT NOT NULL,
    term_id BIGINT NOT NULL,
    max_weekly_hours SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_faculty_term_config UNIQUE (faculty_id, term_id),
    CONSTRAINT ck_faculty_max_hours CHECK (max_weekly_hours > 0),
    CONSTRAINT fk_ftc_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ftc_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    INDEX ix_ftc_term_faculty (term_id, faculty_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS subject (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    subject_code VARCHAR(30) NOT NULL,
    name VARCHAR(140) NOT NULL,
    short_name VARCHAR(80) NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    subject_type ENUM('THEORY', 'LAB') NOT NULL,
    required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    required_room_type ENUM('CLASSROOM', 'LAB') NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uq_subject_department_code UNIQUE (department_id, subject_code),
    CONSTRAINT uq_subject_department_id UNIQUE (department_id, id),
    CONSTRAINT ck_subject_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_subject_consecutive_periods CHECK (required_consecutive_periods > 0),
    CONSTRAINT fk_subject_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    INDEX ix_subject_department_year (department_id, year_no, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS division (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    division_code VARCHAR(20) NOT NULL,
    strength SMALLINT UNSIGNED NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uq_division_year_code UNIQUE (department_id, year_no, division_code),
    CONSTRAINT uq_division_department_id UNIQUE (department_id, id),
    CONSTRAINT ck_division_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_division_strength CHECK (strength > 0),
    CONSTRAINT fk_division_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    INDEX ix_division_department_year (department_id, year_no, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS room (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    room_code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    room_type ENUM('CLASSROOM', 'LAB') NOT NULL,
    capacity SMALLINT UNSIGNED NOT NULL,
    building VARCHAR(100) NULL,
    equipment TEXT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uq_room_department_code UNIQUE (department_id, room_code),
    CONSTRAINT uq_room_department_id UNIQUE (department_id, id),
    CONSTRAINT ck_room_capacity CHECK (capacity > 0),
    CONSTRAINT fk_room_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    INDEX ix_room_department_type (department_id, room_type, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS faculty_subject_eligibility (
    faculty_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    PRIMARY KEY (faculty_id, subject_id),
    CONSTRAINT fk_eligibility_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_eligibility_subject FOREIGN KEY (subject_id) REFERENCES subject (id) ON DELETE RESTRICT,
    INDEX ix_eligibility_subject (subject_id, faculty_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS term_year_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    working_days_per_week TINYINT UNSIGNED NOT NULL,
    periods_per_day TINYINT UNSIGNED NOT NULL,
    generation_timeout_seconds SMALLINT UNSIGNED NOT NULL DEFAULT 300,
    workload_variance_target DECIMAL(12, 4) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_term_year_config UNIQUE (term_id, year_no),
    CONSTRAINT ck_config_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_config_days CHECK (working_days_per_week BETWEEN 1 AND 7),
    CONSTRAINT ck_config_periods CHECK (periods_per_day > 0),
    CONSTRAINT ck_config_timeout CHECK (generation_timeout_seconds BETWEEN 1 AND 300),
    CONSTRAINT ck_config_variance_target CHECK (workload_variance_target IS NULL OR workload_variance_target >= 0),
    CONSTRAINT fk_tyc_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS term_period_time (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    period_no TINYINT UNSIGNED NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_term_period_time UNIQUE (term_id, period_no),
    CONSTRAINT ck_term_period_time_number CHECK (period_no > 0),
    CONSTRAINT ck_term_period_time_order CHECK (start_time < end_time),
    CONSTRAINT fk_term_period_time_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    INDEX ix_term_period_time_term (term_id, period_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS non_teaching_period (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_year_config_id BIGINT NOT NULL,
    day_no TINYINT UNSIGNED NOT NULL,
    period_no TINYINT UNSIGNED NOT NULL,
    label VARCHAR(80) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_non_teaching_slot UNIQUE (term_year_config_id, day_no, period_no),
    CONSTRAINT ck_non_teaching_day CHECK (day_no > 0),
    CONSTRAINT ck_non_teaching_period CHECK (period_no > 0),
    CONSTRAINT fk_ntp_config FOREIGN KEY (term_year_config_id) REFERENCES term_year_config (id) ON DELETE RESTRICT,
    INDEX ix_non_teaching_config (term_year_config_id, day_no, period_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS faculty_availability (
    id BIGINT NOT NULL AUTO_INCREMENT,
    faculty_id BIGINT NOT NULL,
    term_id BIGINT NOT NULL,
    day_no TINYINT UNSIGNED NOT NULL,
    period_no TINYINT UNSIGNED NOT NULL,
    availability_type ENUM('UNAVAILABLE', 'PREFERRED') NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_availability_slot UNIQUE (faculty_id, term_id, day_no, period_no),
    CONSTRAINT ck_availability_day CHECK (day_no > 0),
    CONSTRAINT ck_availability_period CHECK (period_no > 0),
    CONSTRAINT fk_availability_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_availability_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    INDEX ix_availability_term_slot (term_id, day_no, period_no, availability_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS academic_allocation_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    version_status ENUM('APPROVED', 'SUPERSEDED') NOT NULL,
    current_marker TINYINT NULL DEFAULT 1,
    fingerprint CHAR(64) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_allocation_version UNIQUE (term_id, year_no, version_no),
    CONSTRAINT uq_allocation_current UNIQUE (term_id, year_no, current_marker),
    CONSTRAINT uq_allocation_version_id_year UNIQUE (id, term_id, year_no),
    CONSTRAINT ck_allocation_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_allocation_version CHECK (version_no > 0),
    CONSTRAINT ck_allocation_current_marker CHECK (current_marker IS NULL OR current_marker = 1),
    CONSTRAINT fk_allocation_version_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    CONSTRAINT fk_allocation_version_author FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_allocation_latest (term_id, year_no, version_status, version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS division_subject_allocation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    allocation_version_id BIGINT NOT NULL,
    division_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    weekly_hours TINYINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_allocation_division_subject UNIQUE (allocation_version_id, division_id, subject_id),
    CONSTRAINT ck_allocation_weekly_hours CHECK (weekly_hours > 0),
    CONSTRAINT fk_dsa_version FOREIGN KEY (allocation_version_id) REFERENCES academic_allocation_version (id) ON DELETE RESTRICT,
    CONSTRAINT fk_dsa_division FOREIGN KEY (division_id) REFERENCES division (id) ON DELETE RESTRICT,
    CONSTRAINT fk_dsa_subject FOREIGN KEY (subject_id) REFERENCES subject (id) ON DELETE RESTRICT,
    INDEX ix_dsa_division (division_id, allocation_version_id),
    INDEX ix_dsa_subject (subject_id, allocation_version_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS year_timetable (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    status ENUM('NOT_STARTED', 'IN_PROGRESS', 'SUBMITTED', 'REOPENED', 'REVALIDATION_REQUIRED') NOT NULL DEFAULT 'NOT_STARTED',
    current_version_no INT UNSIGNED NOT NULL DEFAULT 0,
    fingerprint CHAR(64) NULL,
    row_version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_year_timetable UNIQUE (term_id, year_no),
    CONSTRAINT ck_year_timetable_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT fk_year_timetable_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    INDEX ix_year_timetable_stage (term_id, status, year_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS timetable_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    year_timetable_id BIGINT NOT NULL,
    division_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    faculty_id BIGINT NOT NULL,
    room_id BIGINT NOT NULL,
    day_no TINYINT UNSIGNED NOT NULL,
    period_no TINYINT UNSIGNED NOT NULL,
    required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_entry_division_slot UNIQUE (year_timetable_id, division_id, day_no, period_no),
    CONSTRAINT uq_entry_faculty_slot UNIQUE (year_timetable_id, faculty_id, day_no, period_no),
    CONSTRAINT uq_entry_room_slot UNIQUE (year_timetable_id, room_id, day_no, period_no),
    CONSTRAINT ck_entry_day CHECK (day_no > 0),
    CONSTRAINT ck_entry_period CHECK (period_no > 0),
    CONSTRAINT ck_entry_block_length CHECK (required_consecutive_periods BETWEEN 1 AND 3),
    CONSTRAINT fk_entry_timetable FOREIGN KEY (year_timetable_id) REFERENCES year_timetable (id) ON DELETE RESTRICT,
    CONSTRAINT fk_entry_division FOREIGN KEY (division_id) REFERENCES division (id) ON DELETE RESTRICT,
    CONSTRAINT fk_entry_subject FOREIGN KEY (subject_id) REFERENCES subject (id) ON DELETE RESTRICT,
    CONSTRAINT fk_entry_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_entry_room FOREIGN KEY (room_id) REFERENCES room (id) ON DELETE RESTRICT,
    INDEX ix_entry_timetable_subject (year_timetable_id, subject_id),
    INDEX ix_entry_faculty (faculty_id, day_no, period_no),
    INDEX ix_entry_room (room_id, day_no, period_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS timetable_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    year_timetable_id BIGINT NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    fingerprint CHAR(64) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_timetable_version UNIQUE (year_timetable_id, version_no),
    CONSTRAINT uq_timetable_version_id_year UNIQUE (id, year_timetable_id),
    CONSTRAINT ck_timetable_version_no CHECK (version_no > 0),
    CONSTRAINT fk_timetable_version_year FOREIGN KEY (year_timetable_id) REFERENCES year_timetable (id) ON DELETE RESTRICT,
    CONSTRAINT fk_timetable_version_author FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS timetable_version_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    timetable_version_id BIGINT NOT NULL,
    division_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    faculty_id BIGINT NOT NULL,
    room_id BIGINT NOT NULL,
    day_no TINYINT UNSIGNED NOT NULL,
    period_no TINYINT UNSIGNED NOT NULL,
    required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    CONSTRAINT uq_version_entry_division_slot UNIQUE (timetable_version_id, division_id, day_no, period_no),
    CONSTRAINT uq_version_entry_faculty_slot UNIQUE (timetable_version_id, faculty_id, day_no, period_no),
    CONSTRAINT uq_version_entry_room_slot UNIQUE (timetable_version_id, room_id, day_no, period_no),
    CONSTRAINT ck_version_entry_block_length CHECK (required_consecutive_periods BETWEEN 1 AND 3),
    CONSTRAINT fk_tve_version FOREIGN KEY (timetable_version_id) REFERENCES timetable_version (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tve_division FOREIGN KEY (division_id) REFERENCES division (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tve_subject FOREIGN KEY (subject_id) REFERENCES subject (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tve_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tve_room FOREIGN KEY (room_id) REFERENCES room (id) ON DELETE RESTRICT,
    INDEX ix_tve_faculty (faculty_id, day_no, period_no),
    INDEX ix_tve_room (room_id, day_no, period_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS generation_run (
    id CHAR(36) NOT NULL,
    year_timetable_id BIGINT NOT NULL,
    allocation_version_id BIGINT NOT NULL,
    allocation_fingerprint CHAR(64) NOT NULL,
    initiated_by BIGINT NOT NULL,
    run_status ENUM('QUEUED', 'RUNNING', 'FEASIBLE', 'UNSATISFIABLE', 'TIMED_OUT', 'STALE', 'FAILED') NOT NULL,
    started_at TIMESTAMP(6) NULL,
    finished_at TIMESTAMP(6) NULL,
    nodes_explored BIGINT UNSIGNED NOT NULL DEFAULT 0,
    backtracks BIGINT UNSIGNED NOT NULL DEFAULT 0,
    elapsed_millis BIGINT UNSIGNED NOT NULL DEFAULT 0,
    score DECIMAL(14, 4) NULL,
    preference_matches INT UNSIGNED NOT NULL DEFAULT 0,
    workload_variance DECIMAL(14, 4) NULL,
    relaxed_tier TINYINT UNSIGNED NULL,
    failure_summary VARCHAR(2000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_generation_year FOREIGN KEY (year_timetable_id) REFERENCES year_timetable (id) ON DELETE RESTRICT,
    CONSTRAINT fk_generation_allocation FOREIGN KEY (allocation_version_id) REFERENCES academic_allocation_version (id) ON DELETE RESTRICT,
    CONSTRAINT fk_generation_user FOREIGN KEY (initiated_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_generation_year_status (year_timetable_id, run_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS generation_run_source_year (
    generation_run_id CHAR(36) NOT NULL,
    source_year_no TINYINT UNSIGNED NOT NULL,
    timetable_version_id BIGINT NOT NULL,
    source_fingerprint CHAR(64) NOT NULL,
    PRIMARY KEY (generation_run_id, source_year_no),
    CONSTRAINT ck_generation_source_year CHECK (source_year_no BETWEEN 1 AND 3),
    CONSTRAINT fk_grsy_run FOREIGN KEY (generation_run_id) REFERENCES generation_run (id) ON DELETE RESTRICT,
    CONSTRAINT fk_grsy_version FOREIGN KEY (timetable_version_id) REFERENCES timetable_version (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS validation_run (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NULL,
    is_combined BOOLEAN NOT NULL DEFAULT FALSE,
    run_status ENUM('PASSED', 'FAILED', 'RULE_FAILED') NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT ck_validation_year CHECK (year_no IS NULL OR year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_validation_scope CHECK ((is_combined = TRUE AND year_no IS NULL) OR (is_combined = FALSE AND year_no IS NOT NULL)),
    CONSTRAINT fk_validation_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    CONSTRAINT fk_validation_user FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_validation_term_scope (term_id, is_combined, year_no, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS validation_run_year (
    validation_run_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    timetable_version_id BIGINT NOT NULL,
    source_fingerprint CHAR(64) NOT NULL,
    PRIMARY KEY (validation_run_id, year_no),
    CONSTRAINT ck_validation_run_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT fk_vry_run FOREIGN KEY (validation_run_id) REFERENCES validation_run (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vry_version FOREIGN KEY (timetable_version_id) REFERENCES timetable_version (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS violation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    validation_run_id BIGINT NOT NULL,
    rule_id VARCHAR(80) NOT NULL,
    severity ENUM('HARD', 'SOFT') NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    other_year_no TINYINT UNSIGNED NULL,
    division_id BIGINT NULL,
    resource_type VARCHAR(30) NULL,
    resource_id BIGINT NULL,
    day_no TINYINT UNSIGNED NULL,
    period_no TINYINT UNSIGNED NULL,
    message VARCHAR(1000) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_violation_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT ck_violation_other_year CHECK (other_year_no IS NULL OR other_year_no BETWEEN 1 AND 4),
    CONSTRAINT fk_violation_run FOREIGN KEY (validation_run_id) REFERENCES validation_run (id) ON DELETE RESTRICT,
    CONSTRAINT fk_violation_division FOREIGN KEY (division_id) REFERENCES division (id) ON DELETE RESTRICT,
    INDEX ix_violation_run_severity (validation_run_id, severity, rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS master_timetable (
    id BIGINT NOT NULL AUTO_INCREMENT,
    term_id BIGINT NOT NULL,
    status ENUM('NOT_READY', 'VALIDATION_FAILED', 'AWAITING_HOD_APPROVAL', 'APPROVED', 'PUBLISHED') NOT NULL DEFAULT 'NOT_READY',
    current_version_no INT UNSIGNED NOT NULL DEFAULT 0,
    combined_validation_run_id BIGINT NULL,
    row_version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_master_term UNIQUE (term_id),
    CONSTRAINT fk_master_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    CONSTRAINT fk_master_validation FOREIGN KEY (combined_validation_run_id) REFERENCES validation_run (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS master_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    master_timetable_id BIGINT NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    fingerprint CHAR(64) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_master_version UNIQUE (master_timetable_id, version_no),
    CONSTRAINT fk_master_version_master FOREIGN KEY (master_timetable_id) REFERENCES master_timetable (id) ON DELETE RESTRICT,
    CONSTRAINT fk_master_version_user FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS master_version_year (
    master_version_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    timetable_version_id BIGINT NOT NULL,
    source_fingerprint CHAR(64) NOT NULL,
    PRIMARY KEY (master_version_id, year_no),
    CONSTRAINT ck_master_version_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT fk_mvy_master_version FOREIGN KEY (master_version_id) REFERENCES master_version (id) ON DELETE RESTRICT,
    CONSTRAINT fk_mvy_timetable_version FOREIGN KEY (timetable_version_id) REFERENCES timetable_version (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS approval_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    master_timetable_id BIGINT NOT NULL,
    acted_by BIGINT NOT NULL,
    decision ENUM('APPROVED', 'REJECTED') NOT NULL,
    remarks VARCHAR(2000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_approval_master FOREIGN KEY (master_timetable_id) REFERENCES master_timetable (id) ON DELETE RESTRICT,
    CONSTRAINT fk_approval_user FOREIGN KEY (acted_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_approval_master_time (master_timetable_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS approval_record_reopened_year (
    approval_record_id BIGINT NOT NULL,
    year_no TINYINT UNSIGNED NOT NULL,
    PRIMARY KEY (approval_record_id, year_no),
    CONSTRAINT ck_reopened_year CHECK (year_no BETWEEN 1 AND 4),
    CONSTRAINT fk_reopened_approval FOREIGN KEY (approval_record_id) REFERENCES approval_record (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    department_id BIGINT NOT NULL,
    actor_user_id BIGINT NULL,
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id VARCHAR(80) NULL,
    old_status VARCHAR(40) NULL,
    new_status VARCHAR(40) NULL,
    reason VARCHAR(2000) NULL,
    detail JSON NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_department FOREIGN KEY (department_id) REFERENCES department (id) ON DELETE RESTRICT,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_audit_department_time (department_id, created_at),
    INDEX ix_audit_entity (entity_type, entity_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    notification_type VARCHAR(60) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    read_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_notification_user_time (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS change_request (
    id BIGINT NOT NULL AUTO_INCREMENT,
    faculty_id BIGINT NOT NULL,
    term_id BIGINT NOT NULL,
    request_status ENUM('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'SUBMITTED',
    request_text VARCHAR(2000) NOT NULL,
    decision_text VARCHAR(2000) NULL,
    reviewed_by BIGINT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_change_faculty FOREIGN KEY (faculty_id) REFERENCES faculty (id) ON DELETE RESTRICT,
    CONSTRAINT fk_change_term FOREIGN KEY (term_id) REFERENCES semester_term (id) ON DELETE RESTRICT,
    CONSTRAINT fk_change_reviewer FOREIGN KEY (reviewed_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    INDEX ix_change_term_status (term_id, request_status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
