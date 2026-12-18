# Requirement Traceability and Status

Requirement traceability, initially compiled at Checkpoint 3. Phase 7 evidence and current status are consolidated in [SYSTEM_TEST_REPORT.md](SYSTEM_TEST_REPORT.md). Priority follows the master spec where it overrides source workbook labels.

| ID | Requirement summary | Priority | Engine | Status | Planned test/evidence |
|---|---|---|---|---|---|
| FR-01 | HOD manages department, faculty, subject, division, room and year records; validate fields/duplicates and protect used records | Mandatory | E1/E4 | PARTIAL (department directory CRUD, metadata, filters and status toggles implemented/tested; full reference-protection and browser coverage remain) | HOD directory integration tests and TC16; see system report gaps |
| FR-02 | HOD configures term/year constraints and versioned division-subject hours, cumulative faculty workload, room types/capacity; coordinators read their allowed approved allocation | Mandatory | E1/E4 | PARTIAL (HOD allocation/master-data management and shared days/periods/clock-times/break configuration tested; workload and room-availability setup remain) | Allocation, directory and calendar authorization API tests passed |
| FR-03 | Store unavailable and preferred faculty slots and supply to generator | Mandatory | E1/E2 | PASS (API: Faculty self-service preference/unavailable read/write is persisted and E2/E3 enforce it; browser acceptance pending) | Availability integration test and E2/E3 validation tests passed |
| FR-04 | Generate one year at a time in order using latest approved HOD allocation and honoring earlier submitted faculty/room slots | Mandatory | E2/E4 | IMPLEMENTED (sequential API workflow and provenance tested) | Four-year API integration test passed; full TC05/system matrix pending |
| FR-05 | Score preferences/workload balance; relax preferences before balance, never hard rules | Core-lite | E2 | IMPLEMENTED (engine unit-tested) | E2 scoring/relaxation tests passed |
| FR-06 | Detect faculty, room and section clashes and report details | Mandatory | E3 | IMPLEMENTED (engine unit-tested) | E3 clash tests passed; cross-year combined workflow passed |
| FR-07 | Check required hours, faculty max, lab rooms; refuse submit with hard violation | Mandatory | E3/E4 | IMPLEMENTED (also checks configured room types and consecutive blocks) | E3 tests, TC16 and four-year API submission test passed |
| FR-08 | Hashed login and backend enforcement for four permission sets | Mandatory | E4 | IMPLEMENTED (BCrypt/JWT, lockout, plus institutional-match and OTP faculty registration held pending until ADMIN_HOD approval; backend role/subtype authorization across HOD, both coordinator types and Faculty) | TC01–TC03, FacultyAccountApprovalIntegrationTest and browser role sign-ins |
| FR-09 | Faculty sees own approved combined timetable/workload read-only | Mandatory | E4 | IMPLEMENTED (published schedule only, scoped to linked Faculty account) | TC14 API before/after publication and browser view |
| FR-10 | Faculty change requests and HOD decision flow | Stretch (workbook: Challenge) | E4 | NOT IMPLEMENTED | Future, UC mapping |
| FR-11 | Year/division/faculty/room/master views and reports | Mandatory | E4 | PARTIAL (HOD directory, dashboard/history and year-scoped faculty/room resource reports implemented; report export remains) | Resource-report, directory/dashboard/history API tests passed; browser coverage pending |
| FR-12 | Numbered year/master versions and earlier version retrieval | Core-lite immutable versions; comparison UI stretch | E1/E4 | PARTIAL (submitted versions and decisions/audit events retrievable; side-by-side comparison remains) | History API integration test and version workflow tests passed |
| FR-13 | Notify affected users on specified events | Stretch (workbook: Challenge) | E4 | PARTIAL (faculty registration/password-reset OTP and approval/rejection notices implemented; real SMTP delivery not verified; timetable event notices remain future) | FacultyAccountApprovalIntegrationTest uses development outbox; configure SMTP to verify actual delivery |
| FR-14 | Generate N only after prior year submitted, backend enforced | Mandatory | E4 | IMPLEMENTED (backend stage gate tested) | Year 2 generation denied before Year 1 submission |
| FR-15 | Fresh-valid submit locks year and shares Year 1 | Mandatory | E4 | OWNER-UPDATED: coordinator slot edits automatically reopen submitted years; later years require revalidation; publication is invalidated | TC08, TC11–TC14, TC23 |
| FR-16 | Supply all earlier submitted entries as occupied slots and persist source versions together with the allocation version | Mandatory | E1/E2/E4 | IMPLEMENTED (generation run persists allocation and source-year versions/fingerprints) | Sequential four-year API flow and E2 provenance tests passed |
| FR-17 | Combined four-year cross-year conflict/workload validation | Mandatory | E3/E4 | IMPLEMENTED (combined E3 validation and workflow gate tested) | Combined validation passed on a four-year MySQL-backed flow |
| FR-18 | Reopen/change flags later years; explicit revalidation | Mandatory | E4 | IMPLEMENTED (reopen/edit and sequential descendant revalidation/resubmission tested) | TC11–TC13 |
| FR-19 | HOD review/approve/reject with remarks; rejection reopens selected years | Mandatory | E4 | IMPLEMENTED (approval and rejection paths tested) | Four-year HOD approval/publication and rejection API tests passed |
| FR-20 | Block publication with hard violations or stale validation | Mandatory | E3/E4 | PARTIAL (hard/stale publish gate and fingerprint recheck implemented; stale API scenario pending) | E3 publish-gate unit test and successful fresh publish API test passed |
| NFR-01 | Pilot generation ≤5 minutes/year | Mandatory | E2 | IMPLEMENTED for synthetic pilot inputs | TC15: 12 CSP runs; latest run 0.608–1.064 seconds each; end-to-end pilot API also measured below 5 minutes |
| NFR-02 | Detect seeded clashes with no false positives | Mandatory | E3 | IMPLEMENTED (seeded clash and clean schedule unit cases pass) | ValidationEngineTest seeded clean/clash scenarios passed |
| NFR-03 | BCrypt and role+subtype checks on every protected endpoint; lock after 5 failures | Mandatory | E4 | IMPLEMENTED for current protected routes; pending/rejected account requests are denied | TC01–TC03, lockout, pending JWT denial and HOD/coordinator/Faculty API authorization tests |
| NFR-04 | Faculty timetable within 3 clicks | Challenge | E4/UI | IMPLEMENTED (manual pilot walkthrough; one click after sign-in and default term selection) | Faculty browser workflow in Checkpoint 4 |
| NFR-05 | Reject invalid references and prevent duplicate bookings under concurrent edits | Mandatory | E1 | PARTIAL (DB constraints, reference checks, concurrent allocation versioning implemented) | E1 concurrent mutation test and invalid schedule edit API test passed |
| NFR-06 | Browser compatibility and 360 px usable screens | Challenge | UI | PARTIAL (responsive styles exist; required viewport/browser matrix not measured) | 360 px/cross-browser test remains |
| NFR-07 | Audit status changes with user/time/reason | Core (owner-confirmed) | E1/E4 | PARTIAL (mutations/transitions write audit; HOD history retrieves events; full workflow reason coverage remains) | Directory audit assertions and history API integration tests passed; see report |
| NFR-08 | Generation reads one consistent snapshot of earlier submitted years | Mandatory | E1/E2 | PARTIAL (repeatable-read snapshot and freshness locks implemented; mutation-race test pending) | Sequential source-version integration test passed |

## Use-case traceability

All use cases below are present in the workbook. Status distinguishes implemented backend portions from later browser or reporting work. UC-01..UC-19 are preserved verbatim in `source/Miniproject_S1_Workbook.md`.

| ID | Actor / flow summary | Status |
|---|---|---|
| UC-01 | All users — log in | IMPLEMENTED (JWT/BCrypt and lockout; faculty self-registration requires OTP then manual HOD approval; protected access requires ACTIVE status) |
| UC-02 | HOD — manage master data | PARTIAL (directory CRUD/search/status actions implemented; full reference protection and browser coverage remain) |
| UC-03 | HOD — configure term constraints | PARTIAL (working-day/period counts, generation timeout, non-teaching periods and period clock times configurable; broader resource constraints remain) |
| UC-04 | Faculty — submit availability/preferences | IMPLEMENTED (API read/write and calendar-bound validation tested; browser acceptance pending) |
| UC-05 | Coordinators — generate permitted year using earlier years | IMPLEMENTED (backend and browser sequential generation verified for Years 1–4) |
| UC-06 | Coordinators — validate and edit a year | IMPLEMENTED (backend validation/edit path tested and Year 1 browser edit/submit verified) |
| UC-07 | HOD — publish master timetable | IMPLEMENTED (backend and HOD browser publication verified) |
| UC-08 | HOD — review/approve or reject master | IMPLEMENTED (backend approval/rejection paths tested) |
| UC-09 | Faculty — view own combined timetable | IMPLEMENTED (authenticated published timetable browser view verified) |
| UC-10 | HOD — view reports | PARTIAL (dashboard/history/resource reports available; report exports remain) |
| UC-11 | Coordinator — submit year | IMPLEMENTED (backend submission path tested) |
| UC-12 | HOD — reopen submitted year | IMPLEMENTED (backend reopening and descendant invalidation tested) |
| UC-13 | All-Year Coordinator — combined validation | IMPLEMENTED (backend four-year validation path tested) |
| UC-14 | Coordinator — revalidate flagged year | IMPLEMENTED (flagged years validated and resubmitted sequentially in API integration test) |
| UC-15 | Coordinators — preview generation snapshot | NOT IMPLEMENTED |
| UC-16 | Authorized user — inspect timetable versions | PARTIAL (HOD can retrieve submitted version history; comparison UI remains) |
| UC-17 | HOD — inspect audit history | PARTIAL (HOD history API returns recent audit events; broader filters/reports remain) |
| UC-18 | Faculty — view workload | IMPLEMENTED (authenticated term workload shown with published schedule) |
| UC-19 | Faculty — update own availability/preferences | IMPLEMENTED (own-account API persistence and bounds validation tested) |

The supplied blueprint TC01–TC15 outcomes, additional TC16–TC24 coverage, faculty approval tests and current automated evidence are detailed in [SYSTEM_TEST_REPORT.md](SYSTEM_TEST_REPORT.md). At the latest verification, 55 automated tests passed; unverified scope is listed explicitly in that report.
