# Implemented API and Remaining Routes

All implemented routes are department-scoped, DTO-based and checked by Spring Security and method-level authorization. Protected APIs require a bearer JWT from `POST /api/auth/login`. The JWT filter reloads the user's current enabled state, role and coordinator subtype from MySQL on each request so account lockout or role changes take effect immediately.

## Authentication

| Route | Purpose | Access |
|---|---|---|
| `POST /api/auth/login` | Accepts `{ "departmentCode", "username", "password" }`; checks BCrypt hash and locks account after five failed passwords | Public |
| `POST /api/auth/faculty/register` | Starts registration against an existing HOD-created faculty record and sends an institutional email OTP | Public; matching faculty master record required |
| `POST /api/auth/faculty/verify-otp` | Verifies a short-lived, single-use registration or reset code | Public |
| `POST /api/auth/faculty/resend-otp` | Resends a code after the cooldown; invalidates the previous code | Public |
| `POST /api/auth/faculty/password` | Sets registration password (account stays pending) or completes faculty password reset | Public; verified challenge required |
| `POST /api/auth/faculty/forgot-password` | Starts faculty password reset with a generic response | Public |
| `GET /api/auth/faculty/approvals` | Lists pending registrations with their matching master-record details | Admin/HOD only |
| `POST /api/auth/faculty/approvals/{challengeId}/decision` | Approves or rejects; rejection requires a reason of at most 500 characters | Admin/HOD only |
| `GET /api/auth/me` | Return current user identity, role, and department | Authenticated |
| `GET /api/health` | Report application and MySQL status | Public |

## HOD allocation management

These routes are separate from coordinator timetable routes. Every successful mutation creates a new immutable approved allocation version, fingerprints it, retains previous versions, and records an audit event in the same transaction.

| Route | Purpose | Access |
|---|---|---|
| `GET /api/hod/terms/{termId}/years/{year}/allocations` | View latest approved allocation | Admin/HOD in the term's department |
| `POST /api/hod/terms/{termId}/years/{year}/allocations` | Create assignment with `{ "divisionId", "subjectId", "weeklyHours" }` | Admin/HOD only |
| `PUT /api/hod/terms/{termId}/years/{year}/allocations/{divisionId}/{subjectId}` | Change weekly hours with `{ "weeklyHours" }` | Admin/HOD only |
| `DELETE /api/hod/terms/{termId}/years/{year}/allocations/{divisionId}/{subjectId}` | Remove assignment from the next version | Admin/HOD only |
| `GET /api/years/{year}/allocations?termId={termId}` | View the latest HOD allocation | First-Year Coordinator: Year 1; All-Year Coordinator: Years 2–4; HOD: any year |

No coordinator allocation write route exists. Wrong-role and wrong-department requests are denied in the backend.

## Coordinator timetable workflow

| Route | Purpose | Access |
|---|---|---|
| `POST /api/years/{year}/generate?termId={termId}` | Synchronously generate a year using the latest HOD allocation; returns `runId` and solver result | First-Year Coordinator: Year 1; All-Year Coordinator: Years 2–4 |
| `GET /api/years/{year}/entries?termId={termId}` | Read the current timetable entries | Coordinator for that year; HOD read access |
| `GET /api/years/{year}/grid-options?termId={termId}` | Return database-backed divisions, faculty, rooms and subject labels for division/faculty/room/all-division timetable views | Coordinator for that year; HOD read access |
| `GET /api/years/{year}/assignment-options?termId={termId}&dayNo={day}&periodNo={period}&excludeEntryId={id}` | Return active divisions, HOD-allocated subjects, eligible faculty with workload/availability, and compatible rooms with their current occupant | Coordinator for that year |
| `GET /api/years/{year}/resources?termId={termId}` | Read faculty workloads, room use, current room assignments, term faculty availability and configured breaks for the year | HOD: any year; First-Year Coordinator: Year 1; All-Year Coordinator: Years 2–4 |
| `PUT /api/hod/terms/{termId}/faculty-workloads/{facultyId}` | Set `{ "maximumWeeklyPeriods" }` for active faculty in the selected term; submitted years are marked for revalidation after a change | Admin/HOD only |
| `POST /api/years/{year}/entries?termId={termId}` | Persist a manual assignment session, including consecutive periods; E3 checks draft slot rules before save and full weekly-hour validation still gates submission | Coordinator for that year; draft/reopened, or automatically reopened on first edit after submission |
| `PUT /api/years/{year}/entries/{entryId}?termId={termId}` | Edit a complete consecutive session block, including division, subject, faculty, room, day and period, after E3 draft validation | Coordinator for that year; a submitted year is automatically reopened on first edit |
| `DELETE /api/years/{year}/entries/{entryId}?termId={termId}` | Clear the selected consecutive session block; full validation is required before resubmission | Coordinator for that year; draft/reopened, or automatically reopened on first edit after submission |
| `POST /api/years/{year}/validate?termId={termId}` | Run E3 validation and return rule violations | Coordinator for that year |
| `POST /api/years/{year}/submit?termId={termId}` | Validate, save immutable version and set status to `SUBMITTED` | Coordinator for that year; prior years must be submitted |
| `GET /api/years/{year}/status?termId={termId}` | Read state and current version | Coordinator for that year; HOD read access |
| `POST /api/hod/terms/{termId}/years/{year}/reopen` | Reopen a submitted year and mark later submitted years `REVALIDATION_REQUIRED` | Admin/HOD only |
| `POST /api/hod/terms/{termId}/timetables/reset` | Clear active timetable entries for all four years, reset their states to `IN_PROGRESS`, invalidate the master publication, and retain immutable version/audit history and HOD allocations | Admin/HOD only |

Generation reads allocation and source-year data in a repeatable-read snapshot. It records allocation version/fingerprint and earlier-year version/fingerprint values. Before saving results, it locks the relevant year configuration and timetable rows, verifies the inputs are still current, independently validates output with E3, and discards stale or partial output. Generation is synchronous and honors the configured timeout, capped at 300 seconds per year.

## Combined validation, review and publication

| Route | Purpose | Access |
|---|---|---|
| `POST /api/master/terms/{termId}/validate` | Validate all four submitted year snapshots together and set `AWAITING_HOD_APPROVAL` only when valid | All-Year Coordinator or HOD |
| `POST /api/master/terms/{termId}/review` | Accepts `{ "decision": "APPROVED"|"REJECTED", "remarks", "reopenYears": [] }`; rejection reopens selected submitted years and flags later years | Admin/HOD only |
| `POST /api/master/terms/{termId}/publish` | Freeze a master version only after fresh combined validation and HOD approval | Admin/HOD only |
| `GET /api/master/terms/{termId}/status` | Read master workflow status | Coordinator or HOD in department |

HOD approval and publication recheck that all four submitted timetable versions and the latest allocation fingerprints still match the combined validation. A coordinator's first slot edit to a submitted year automatically changes it to `REOPENED`, marks later submitted years `REVALIDATION_REQUIRED`, and invalidates the master publication. Resubmission still requires E3 validation and the sequential year order. HOD can also reopen a year explicitly; no separate `LOCKED` state exists.

Errors use `ApiError`: 400 invalid request, 401 missing/invalid credentials, 403 wrong role/subtype/department, 404 missing resource, and 409 invalid state or data conflict. Bean Validation reports field errors.

## Terms and Faculty self-service

| Route | Purpose | Access |
|---|---|---|
| `GET /api/terms` | List terms in the authenticated user's department | Authenticated |
| `GET /api/terms/{termId}/years/{year}/config` | Return working days and periods per day for the editor | Authenticated user in the term's department |
| `GET /api/faculty/me/timetable?termId={termId}` | Return the signed-in linked Faculty user's entries from the published combined timetable plus weekly load/max | Faculty only; linked account and department scope |
| `GET /api/faculty/me/workload?termId={termId}` | Return the same published entries and workload summary | Faculty only; linked account and department scope |
| `GET /api/faculty/me/availability?termId={termId}` | Read the signed-in faculty member's availability preferences for the term | Faculty only; linked account and department scope |
| `PUT /api/faculty/me/availability?termId={termId}` | Save one `{ "dayNo", "periodNo", "availabilityType" }` preference (`UNAVAILABLE` or `PREFERRED`) within configured calendar bounds | Faculty only; linked account and department scope |
| `DELETE /api/faculty/me/availability?termId={termId}&dayNo={dayNo}&periodNo={periodNo}` | Remove one of the signed-in Faculty user's own availability preferences | Faculty only; linked account and department scope |

## HOD term calendar

All calendar routes are department-scoped and Admin/HOD-only. The calendar is shared across all four years in a term. Updating dimensions updates the four existing `term_year_config` rows; break slots are replicated to each year configuration. Submitted years become `REVALIDATION_REQUIRED` and the current master publication is invalidated after an actual change. If reducing dimensions would strand a break or faculty preference outside the new calendar, the update is rejected until those slots are removed.

| Route | Purpose |
|---|---|
| `GET /api/hod/terms/{termId}/calendar` | Read the four year calendar rows and shared non-teaching periods |
| `PUT /api/hod/terms/{termId}/calendar` | Save `{ "workingDaysPerWeek", "periodsPerDay", "generationTimeoutSeconds" }` for all years |
| `PUT /api/hod/terms/{termId}/calendar/period-times/{periodNo}` | Save one `{ "startTime", "endTime" }` interval; intervals must follow period order without overlap |
| `POST /api/hod/terms/{termId}/calendar/breaks` | Add or update a shared `{ "dayNo", "periodNo", "label" }` break |
| `DELETE /api/hod/terms/{termId}/calendar/breaks/{dayNo}/{periodNo}` | Remove a shared break slot |

## HOD directories and history

All directory routes below are department-scoped and require Admin/HOD authorization. The schema and directory forms support faculty contact/designation/specialization, subject short name/required room type, division year/code/strength, and room building/equipment metadata in addition to codes, types and capacity. Subject block length follows the E3 policy: one period for theory, three consecutive periods for labs. E2 schedules using that policy, and E3 validates it. The CSP randomizes candidate order only among equally ranked choices; it still searches for a feasible constraint-satisfying timetable.

Admin/HOD can manage teaching qualifications with `GET /api/hod/directory/eligibility`, `POST /api/hod/directory/eligibility` (`{ "facultyId": 1, "subjectId": 2 }`), and `DELETE /api/hod/directory/eligibility/{facultyId}/{subjectId}`. Both records must be active and belong to the HOD's department. Each change is audited and marks affected submitted years and master publications for revalidation; specialization text is descriptive and does not implicitly grant eligibility.

`requiredConsecutivePeriods` defaults to `1`. When configured above one, `weeklyHours` must be divisible by that block length; E2 schedules the resulting adjacent periods together and E3 rejects any incomplete or split block before submission/publication.

| Route | Purpose |
|---|---|
| `GET /api/hod/directory/{faculty|subjects|divisions|rooms}` | Read department master-data directory |
| `POST /api/hod/directory/{faculty|subjects|divisions|rooms}` | Create a master-data record with supported optional metadata |
| `PUT /api/hod/directory/{kind}/{id}` | Update supported fields for one department record |
| `PUT /api/hod/directory/{kind}/{id}/active` | Activate or deactivate a record |
| `GET /api/hod/terms/{termId}/history` | Read submitted versions, HOD decisions, and up to 200 recent department audit events |
| `GET /api/hod/dashboard?termId={termId}` | Return active faculty, subject, division, classroom and lab counts plus current allocation counts by year |

## Remaining work

Period start/end clock times, term lifecycle management, generation-run polling, side-by-side history comparison/report exports, full resource availability matrices, and complete responsive/cross-browser acceptance remain. Phase 7 outcomes and remaining test gaps are documented in `SYSTEM_TEST_REPORT.md`; the local demo walkthrough is in `LOCAL_DEMO.md`.
