# Local setup and demo walkthrough

This guide describes the synthetic local pilot. It is a teaching/demo environment, not institutional timetable data. Keep it on the local machine; do not enable its seed on a production database.

## Before starting

On the project workspace used for the Phase 7 verification, MySQL Community Server 8.4.13 is already provisioned on `127.0.0.1:3306`. The app connects to `faculty_timetable_dev`, and automated tests connect to `faculty_timetable_test`. XAMPP MariaDB 10.4.32 is not used. For a new machine, install/configure MySQL 8.x explicitly, create the application and test databases/users, and initialize them from `database/schema.sql`; do not silently substitute MariaDB.

Java 25 and the Maven Wrapper are used here. From PowerShell in the project root, run the checks and start the app:

```powershell
cd backend
.\mvnw.cmd -B clean verify
.\mvnw.cmd spring-boot:run
```

The first command should end with `BUILD SUCCESS` and runs against MySQL. Keep the second command open while using the app. Check `http://127.0.0.1:8080/api/health`, then open `http://127.0.0.1:8080/`.

## Local accounts

All accounts use department code `CSE`.

| Username | Role | Local password setting |
|---|---|---|
| `admin` | Admin/HOD | `local.bootstrap-admin-password` |
| `fy-coordinator` | First-Year Coordinator | `local.demo-password` |
| `all-coordinator` | All-Year Coordinator | `local.demo-password` |
| `faculty-demo` | Faculty | `local.demo-password` |

The passwords are generated/stored only in the ignored `backend/src/main/resources/application-local.properties`. Retrieve them locally when needed; never copy them into a tracked file. The example configuration contains placeholders only. Demo accounts are seeded only when `local.demo-data-enabled=true` and `local.demo-password` is set. The seed runs once for the `LOCAL-DEMO-2026S1` term and skips an existing term.

## Role walkthrough

1. **Admin/HOD:** sign in as `admin`, view the current year allocations, and use the HOD allocation API/UI to add, update or remove a division-subject weekly-hour assignment. Each valid save creates and activates the next immutable approved version. There is no second allocation approval action. Review the allocation version/fingerprint shown under the table.
2. **First-Year Coordinator:** sign in as `fy-coordinator`, select the local demo term, view the read-only HOD allocation, generate Year 1, optionally change a generated day/period, validate and submit. Submission locks that year.
3. **All-Year Coordinator:** sign in as `all-coordinator`. Generate and submit Year 2, then Year 3, then Year 4. The backend denies generation until each preceding year is submitted. Each response records the allocation version and source versions used.
4. **Admin/HOD:** return to `admin`, run combined validation, approve with remarks, then publish.
5. **Faculty:** sign in as `faculty-demo` and choose **Load my timetable**. The published entries and assigned/max weekly periods are shown. The faculty account sees no timetable entries before publication.

To demonstrate corrections, use the HOD reopen action for a submitted year. That year becomes `REOPENED`; later submitted years become `REVALIDATION_REQUIRED`. Regenerate or edit and resubmit the reopened year, then validate and resubmit the later years in sequence before combined validation and publication.

## Synthetic pilot assumptions

The seeded catalog has **30 subjects total** split 8/8/7/7 across Years 1–4 and one division (`A`) per year. For a compact feasible demonstration, the seed creates one HOD allocation per year: the first theory subject requires three periods per week. It seeds eight rooms (five classrooms and three labs) and four faculty, each with a 20-period weekly maximum. These are pilot assumptions, not confirmed institutional data. The subject distribution, division assignments and hours are HOD-configurable in the application; room and workload master data are stored in database configuration and are not managed by this demo UI.

The real backtracking CSP solver generates each timetable. It observes the current HOD allocation version, faculty eligibility/availability, calendar, rooms and earlier submitted year slots. E3 independently validates candidate changes and submission. The hard constraints are never relaxed. The optional one-session-per-subject-per-day rule remains stretch work.

## API and role boundaries

The implemented routes and role scopes are listed in [api/proposed-api.md](api/proposed-api.md). Coordinator reads use `GET /api/years/{year}/allocations?termId={termId}`. Allocation writes are confined to the HOD routes under `/api/hod/terms/.../allocations`; coordinator UI/API actions cannot modify allocation pairs or weekly hours. See [SYSTEM_TEST_REPORT.md](SYSTEM_TEST_REPORT.md) for real verification results and gaps.

## Troubleshooting

- **Login fails:** check that department code is `CSE`; use the role's matching local password property. Five failed passwords lock that local account.
- **No term appears:** the opt-in local seed has not run. Confirm the local-only demo settings, restart the app, and inspect its startup output.
- **No allocation appears:** check the selected year. Seeded allocations exist for each year; no other real/institutional allocations are assumed.
- **Year generation is refused:** confirm that prior years are `SUBMITTED`, the selected allocation has an eligible faculty member, and the term has a calendar configuration.
- **Publish is refused:** run combined validation again, resolve every hard violation, obtain HOD approval, and publish while the validated versions are still current.
- **Port 8080 is occupied:** set `SERVER_PORT` to another local port, then use that port in the browser.
