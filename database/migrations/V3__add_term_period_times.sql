-- Store the wall-clock interval for each numbered period in a term.
-- No historical times are inferred: HOD must enter the real schedule.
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
