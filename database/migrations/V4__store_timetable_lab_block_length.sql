UPDATE subject
SET required_consecutive_periods = 3
WHERE subject_type = 'LAB' AND required_consecutive_periods NOT IN (2, 3);

ALTER TABLE timetable_entry
    ADD COLUMN required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_entry_block_length CHECK (required_consecutive_periods BETWEEN 1 AND 3);

UPDATE timetable_entry e
JOIN subject s ON s.id = e.subject_id
SET e.required_consecutive_periods = CASE WHEN s.subject_type = 'LAB' THEN s.required_consecutive_periods ELSE 1 END;

ALTER TABLE timetable_version_entry
    ADD COLUMN required_consecutive_periods TINYINT UNSIGNED NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_version_entry_block_length CHECK (required_consecutive_periods BETWEEN 1 AND 3);

UPDATE timetable_version_entry e
JOIN subject s ON s.id = e.subject_id
SET e.required_consecutive_periods = CASE WHEN s.subject_type = 'LAB' THEN s.required_consecutive_periods ELSE 1 END;
