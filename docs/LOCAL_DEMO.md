# Local setup and demo walkthrough

This guide describes the synthetic local pilot. It is a teaching/demo environment, not institutional timetable data. Keep it on the local machine; do not enable its seed on a production database.

## Before starting

On the project workspace used for the latest verification, MySQL Community Server 8.4.13 is provisioned on `127.0.0.1:3306`. The app connects to `faculty_timetable_dev`, and automated tests connect to `faculty_timetable_test`. XAMPP MariaDB 10.4.32 is not used. For a new machine, install MySQL 8.x, create both databases and least-privilege application/test users, and initialize both databases from `database/schema.sql`; do not silently substitute MariaDB. Configure the matching JDBC environment variables and a random JWT secret as described by `application-example.properties` before running the app or tests.

Java 25 and the Maven Wrapper are used here. From PowerShell in the project root, run the checks and start the app:

```powershell
cd backend
.\mvnw.cmd -B clean verify
.\mvnw.cmd spring-boot:run
```

The first command should end with `BUILD SUCCESS` and runs integration tests against MySQL. Keep the second command open while using the app. Check `http://127.0.0.1:8080/api/health`, then open `http://127.0.0.1:8080/`.

When upgrading a database initialized from an earlier schema, have a MySQL administrator apply the required missing migrations in order (`V2__enrich_master_data.sql`, `V3__add_term_period_times.sql`, `V4__store_timetable_lab_block_length.sql`, `V5__faculty_account_approval_workflow.sql`, then `V6__remove_unused_registration_password_hash.sql`) once each to **each** existing application/test database before starting the updated app or tests. Do not run these migrations after initializing a fresh database from the current `database/schema.sql`; it already includes their final tables and columns. Back up existing data before schema changes. V3 creates an empty time table; it does not invent period times, so enter the actual period schedule under **Term calendar**.

The faculty registration/approval work adds V5 and V6; apply them once and in sequence to each pre-existing database after backup. See [Faculty account registration and approval](FACULTY_ACCOUNT_APPROVAL.md) for the mandatory HOD approval rules and institutional email setup.

## Local accounts

All accounts use department code `CSE`.

| Username | Role | Local password setting |
|---|---|---|
| `admin` | Admin/HOD | `local.bootstrap-admin-password` |
| `fy-coordinator` | First-Year Coordinator | `local.demo-password` |
| `all-coordinator` | All-Year Coordinator | `local.demo-password` |
| `faculty-demo` | Faculty | `local.demo-password` |

The passwords are generated/stored only in the ignored `backend/src/main/resources/application-local.properties`. For this local workspace, read the values from that file when signing in; never copy them into tracked files or share them. The example configuration contains placeholders only. Demo accounts are seeded only when `local.demo-data-enabled=true` and `local.demo-password` is set. The seed runs once for the `LOCAL-DEMO-2026S1` term and skips an existing term.

## Role walkthrough

1. **Admin/HOD:** sign in as `admin`, view the current year allocations, and use the HOD allocation API/UI to add, update or remove a division-subject weekly-hour assignment. Each valid save creates and activates the next immutable approved version. There is no second allocation approval action. Review the allocation version/fingerprint shown under the table.
2. **First-Year Coordinator:** sign in as `fy-coordinator`, select the local demo term, view the read-only HOD allocation, generate Year 1, optionally change a generated day/period, validate and submit. Submission locks that year.
3. **All-Year Coordinator:** sign in as `all-coordinator`. Generate and submit Year 2, then Year 3, then Year 4. The backend denies generation until each preceding year is submitted. Each response records the allocation version and source versions used.
4. **Admin/HOD:** return to `admin`, run combined validation, approve with remarks, then publish.
5. **Faculty:** sign in as `faculty-demo` and choose **Load my timetable**. The published entries and assigned/max weekly periods are shown. The faculty account sees no timetable entries before publication.

## Entering department master data

Admin/HOD can use **Master data directory** to create, edit, activate/deactivate, search and filter faculty, subjects, divisions, classrooms and laboratories. Create the active faculty, subjects, divisions and rooms before configuring academic allocations. The Academic allocations form offers division and subject selectors for the selected year. Current master fields include faculty email/phone/designation/specialization, subject short name/consecutive-period/room-type settings, and room building/equipment metadata. The CSP filters rooms by each subject's configured room type and schedules configured consecutive-period blocks; E3 checks the room type and rejects broken blocks before submission or publication. HOD can also view workflow counts and retrieve timetable version decisions/audit history.

Use **Term calendar** to manage the term-wide number of working days, periods per day, generation time limit, actual period start/end times and shared break slots. These settings apply to all four years. Period intervals must be ordered and cannot overlap. Changing the calendar dimensions flags submitted years for revalidation and invalidates the current master publication. Changing clock times does not alter the timetable slots. Remove break slots, period times or ask faculty to remove preferences outside a smaller proposed calendar before reducing its dimensions.

Coordinators and the HOD can open **Resource reports** and choose any year within their backend-authorized scope. The view reads faculty assigned/max periods, room use and assignments, submitted faculty availability, and non-teaching periods from MySQL. The view is read-only; it does not reserve rooms or edit faculty records.

Faculty accounts linked to faculty profiles can enter one preferred or unavailable day/period under **My timetable**, even before publication. The server checks the configured calendar bounds and saves the preference to MySQL; faculty can remove their own saved preferences. This does not grant faculty any timetable editing or allocation permission. Report exports are not part of this demo UI.

To correct a submitted year, its coordinator can edit a slot directly. The first edit automatically changes that year to `REOPENED`, marks later submitted years `REVALIDATION_REQUIRED`, and invalidates the master publication. Validate and resubmit the edited year, then revalidate and resubmit later years in sequence before combined validation and publication. The HOD can also reopen years explicitly from Review & Publish.

To start a fresh manual timetable while keeping the immutable archive, an Admin/HOD can choose **Clear active timetables** on **Review & Publish**, or call `POST /api/hod/terms/{termId}/timetables/reset`. It clears active slot rows for the selected term, returns all four years to `IN_PROGRESS`, invalidates publication, and preserves allocations, submitted versions and audit history. Rebuild and submit Years 1–4 sequentially.

## Synthetic pilot assumptions

The seeded catalog has **30 subjects total** split 8/8/7/7 across Years 1–4 and one division (`A`) per year. For a compact feasible demonstration, the seed creates one HOD allocation per year: the first theory subject requires three periods per week. It seeds eight rooms (five classrooms and three labs) and four faculty, each with a 20-period weekly maximum. These are pilot assumptions, not confirmed institutional data. The subject distribution, division assignments and hours are HOD-configurable in the application; room and workload master data are stored in database configuration and are not managed by this demo UI.

Open **Timetables** and select the year, term (semester), and division. The weekly grid uses HOD-configured period times and break slots. Coordinators can click an empty cell to add an HOD-allocated subject, eligible faculty member and compatible room, or click an assigned cell to edit it. Faculty workload and availability at the selected time appear in the faculty choices; room choices show the current occupant when a room is already booked. Multi-period sessions are saved together. The same grid can show one division, one faculty member, one room, or all divisions.

The real backtracking CSP solver generates each timetable and displays the saved result in this same grid. It observes the current HOD allocation version, faculty eligibility/availability, calendar, rooms and earlier submitted year slots. E3 checks slot conflicts on draft edits; full required-hours and other validation gates validation/submission. The hard constraints are never relaxed. The optional one-session-per-subject-per-day rule remains stretch work.

## API and role boundaries

The implemented routes and role scopes are listed in [api/proposed-api.md](api/proposed-api.md). Coordinator reads use `GET /api/years/{year}/allocations?termId={termId}`. Allocation writes are confined to the HOD routes under `/api/hod/terms/.../allocations`; coordinator UI/API actions cannot modify allocation pairs or weekly hours. See [SYSTEM_TEST_REPORT.md](SYSTEM_TEST_REPORT.md) for real verification results and gaps.

## Troubleshooting

- **MySQL does not connect:** check `Test-NetConnection 127.0.0.1 -Port 3306`, then check the startup error and the non-secret host, port, database, and username settings in `application-local.properties` or environment variables. Confirm the app user has access to `faculty_timetable_dev` and the test user/schema exist. Confirm the server is MySQL 8.x, not XAMPP MariaDB. Never paste passwords or the JWT secret into logs or shared messages.
- **Schema validation fails at startup:** initialize a fresh database from the current `database/schema.sql`, or apply V2 once to each database created from the old schema. Do not apply V2 twice or to a freshly initialized schema.
- **Login fails:** check that department code is `CSE`; use the role's matching local password property. Five failed passwords lock that local account.
- **No term appears:** the opt-in local seed has not run. Confirm the local-only demo settings, restart the app, and inspect its startup output.
- **No allocation appears:** check the selected year. Seeded allocations exist for each year; no other real/institutional allocations are assumed.
- **Year generation is refused:** confirm that prior years are `SUBMITTED`, the selected allocation has an eligible faculty member, and the term has a calendar configuration.
- **Publish is refused:** run combined validation again, resolve every hard violation, obtain HOD approval, and publish while the validated versions are still current.
- **Port 8080 is occupied:** set `SERVER_PORT` to another local port, then use that port in the browser.
