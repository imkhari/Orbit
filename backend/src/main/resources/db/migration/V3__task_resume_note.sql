-- Additive migration: existing tasks keep a null stopping point.
ALTER TABLE tasks ADD COLUMN resume_note VARCHAR(1000);
