-- The password is written directly to the pending app_user when it is created; do not retain a second copy on the challenge.
ALTER TABLE faculty_auth_challenge DROP COLUMN password_hash;
