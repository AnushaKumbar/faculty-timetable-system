# Implemented API and Remaining Routes

All implemented routes are department-scoped, DTO-based and checked by Spring Security and method-level authorization. Protected APIs require a bearer JWT from `POST /api/auth/login`. The JWT filter reloads the user's current enabled state, role and coordinator subtype from MySQL on each request so account lockout or role changes take effect immediately.

## Authentication

| Route | Purpose | Access |
|---|---|---|
| `POST /api/auth/login` | Accepts `{ "departmentCode", "username", "password" }`; checks BCrypt hash and locks account after five failed passwords | Public |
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
| `GET /api/years/{year}/entries?termId={termId}` | Read the current draft entries | Coordinator for that year; HOD read access |
| `PUT /api/years/{year}/entries/{entryId}?termId={termId}` | Edit division, subject, faculty, room or slot on a draft after validating the proposed schedule with E3 | Coordinator for that year; before submission only |
| `POST /api/years/{year}/validate?termId={termId}` | Run E3 validation and return rule violations | Coordinator for that year |
| `POST /api/years/{year}/submit?termId={termId}` | Validate, save immutable version and set status to `SUBMITTED` | Coordinator for that year; prior years must be submitted |
| `GET /api/years/{year}/status?termId={termId}` | Read state and current version | Coordinator for that year; HOD read access |
| `POST /api/hod/terms/{termId}/years/{year}/reopen` | Reopen a submitted year and mark later submitted years `REVALIDATION_REQUIRED` | Admin/HOD only |

Generation reads allocation and source-year data in a repeatable-read snapshot. It records allocation version/fingerprint and earlier-year version/fingerprint values. Before saving results, it locks the relevant year configuration and timetable rows, verifies the inputs are still current, independently validates output with E3, and discards stale or partial output. Generation is synchronous and honors the configured timeout, capped at 300 seconds per year.

## Combined validation, review and publication

| Route | Purpose | Access |
|---|---|---|
| `POST /api/master/terms/{termId}/validate` | Validate all four submitted year snapshots together and set `AWAITING_HOD_APPROVAL` only when valid | All-Year Coordinator or HOD |
| `POST /api/master/terms/{termId}/review` | Accepts `{ "decision": "APPROVED"|"REJECTED", "remarks", "reopenYears": [] }`; rejection reopens selected submitted years and flags later years | Admin/HOD only |
| `POST /api/master/terms/{termId}/publish` | Freeze a master version only after fresh combined validation and HOD approval | Admin/HOD only |
| `GET /api/master/terms/{termId}/status` | Read master workflow status | Coordinator or HOD in department |

HOD approval and publication recheck that all four submitted timetable versions and the latest allocation fingerprints still match the combined validation. `SUBMITTED` is locked. Reopening uses `REOPENED`; no separate `LOCKED` state exists.

Errors use `ApiError`: 400 invalid request, 401 missing/invalid credentials, 403 wrong role/subtype/department, 404 missing resource, and 409 invalid state or data conflict. Bean Validation reports field errors.

## Terms and Faculty self-service

| Route | Purpose | Access |
|---|---|---|
| `GET /api/terms` | List terms in the authenticated user's department | Authenticated |
| `GET /api/terms/{termId}/years/{year}/config` | Return working days and periods per day for the editor | Authenticated user in the term's department |
| `GET /api/faculty/me/timetable?termId={termId}` | Return the signed-in linked Faculty user's entries from the published combined timetable plus weekly load/max | Faculty only; linked account and department scope |
| `GET /api/faculty/me/workload?termId={termId}` | Return the same published entries and workload summary | Faculty only; linked account and department scope |

## Remaining work

Master-data and term-configuration management endpoints, Faculty availability write APIs, generation-run polling, version history retrieval/comparison, reporting and pending FR/NFR acceptance remain later work. Phase 7 outcomes and remaining test gaps are documented in `SYSTEM_TEST_REPORT.md`; the local demo walkthrough is in `LOCAL_DEMO.md`.
