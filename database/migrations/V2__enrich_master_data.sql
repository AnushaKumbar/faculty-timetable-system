-- Add optional master-data fields used by the HOD directory.
-- Existing records remain valid; subject session defaults are one period in a classroom.
ALTER TABLE faculty
    ADD COLUMN email VARCHAR(254) NULL,
    ADD COLUMN phone VARCHAR(30) NULL,
    ADD COLUMN designation VARCHAR(100) NULL,
    ADD COLUMN specialization VARCHAR(255) NULL;

ALTER TABLE subject
    ADD COLUMN short_name VARCHAR(80) NULL,
    ADD COLUMN required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    ADD COLUMN required_room_type ENUM('CLASSROOM', 'LAB') NULL,
    ADD CONSTRAINT ck_subject_consecutive_periods CHECK (required_consecutive_periods > 0);

ALTER TABLE room
    ADD COLUMN building VARCHAR(100) NULL,
    ADD COLUMN equipment TEXT NULL;

-- Existing lab subjects should continue requiring a lab after the new field is introduced.
UPDATE subject SET required_room_type=CASE WHEN subject_type='LAB' THEN 'LAB' ELSE 'CLASSROOM' END;
