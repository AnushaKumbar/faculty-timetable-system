# Faculty account registration and approval

## Required workflow

1. Admin/HOD creates the faculty master record with the faculty member's employee ID, full name and `@kletech.ac.in` email.
2. Faculty submits those matching details plus a unique username.
3. The service sends a six-digit email code. It expires in ten minutes, is stored only as a BCrypt hash, accepts at most five guesses, and can be resent after 60 seconds. Starting a second request for the same email is also rate-limited for 60 seconds and consumes the earlier unused code.
4. Faculty verifies the code and creates a password of at least 12 characters containing lowercase, uppercase, digit and symbol characters.
5. The new `app_user` remains disabled with status `PENDING_HOD_APPROVAL`; verifying an email never activates an account.
6. Admin/HOD reviews the registration and master record in the approvals API, then approves or rejects it. Approval links `faculty.user_id`, sets the account `ACTIVE`, and records the HOD and timestamp. Rejection records the HOD, timestamp and required reason. Both decisions notify the institutional email.

The login endpoint accepts either username or registered email. Actual role and coordinator subtype always come from the database. Login checks `ACTIVE`, enabled and lock status; the JWT filter repeats those checks on every protected API request. Legacy accounts stay `ACTIVE` after migration. Faculty master records whose name, employee ID or institutional email do not match must be corrected by Admin/HOD before self-registration can proceed.

## Database upgrade

Back up each database first. Apply `V5__faculty_account_approval_workflow.sql` followed by `V6__remove_unused_registration_password_hash.sql` once to every existing application and test database. These migrations preserve existing accounts and data. A fresh database initialized from `database/schema.sql` already has the final columns and table, so do not apply V5 or V6 on top of that schema.

## Email setup

Development defaults to SMTP disabled and writes outgoing test messages under `backend/target/faculty-auth-outbox/` (ignored build output). This is only a local test mechanism; it is not real email delivery. Never enable it as a production delivery path.

For institutional delivery, ask the Google Workspace administrator to approve a dedicated sender such as `noreply@kletech.ac.in` and provide the SMTP relay host, port, permitted sender, TLS requirements and (if required) credentials. Do not use a faculty member's mailbox or assume the app may impersonate arbitrary senders. Set these environment variables in the deployment secret store:

```text
FACULTY_AUTH_SMTP_ENABLED=true
FACULTY_AUTH_MAIL_FROM=noreply@kletech.ac.in
SPRING_MAIL_HOST=<relay host approved by university IT>
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=<relay account, if required>
SPRING_MAIL_PASSWORD=<secret, if required>
SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
```

The same supported integration can use a Workspace SMTP relay with IP allowlisting and no mailbox password when IT permits it. Gmail API/OAuth is not configured in this change: obtain administrator approval and OAuth application credentials before choosing that alternative. No credentials were available here, so institutional delivery has not been tested.

## API routes

- `POST /api/auth/faculty/register`
- `POST /api/auth/faculty/verify-otp`
- `POST /api/auth/faculty/resend-otp`
- `POST /api/auth/faculty/password`
- `POST /api/auth/faculty/forgot-password`
- `GET /api/auth/faculty/approvals` (Admin/HOD only)
- `POST /api/auth/faculty/approvals/{challengeId}/decision` (Admin/HOD only)

Forgot-password responses are intentionally generic. Password reset uses the same OTP expiry, one-use and attempt controls and does not require another HOD approval.
