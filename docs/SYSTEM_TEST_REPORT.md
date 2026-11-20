# Phase 7 System Test Report — Checkpoint 5

**Run date:** 2026-11-20 (Asia/Calcutta)
**Build:** Java 25.0.1, Spring Boot 3.5.16, Maven Wrapper 3.10.1, MySQL 8.4.13
**Result:** `mvnw.cmd -B clean verify` — BUILD SUCCESS; 30 tests, 0 failures, 0 errors, 0 skipped.
**Test schemas:** MySQL `faculty_timetable_test`; integration tests create unique departments and roll back their transactions.
**Performance scope:** TC15 runs the actual E2 CSP solver on a 30-subject catalog (8/8/7/7 by year), one 3-period HOD allocation per target year, one division, eight pilot rooms, four faculty with 20-period maxima, and earlier-year occupied slots. These are synthetic pilot inputs, not institutional load data. Timings are solver elapsed milliseconds and exclude HTTP and database I/O.

## TC01–TC15 results

| Test | Scenario | Result | Evidence |
|---|---|---|---|
| TC01 | Valid login | PASS | `AllocationAuthorizationIntegrationTest.loginIssuesBearerTokenAndLocksAfterFiveFailedPasswords`; local browser sign-ins for HOD, both coordinator types and Faculty |
| TC02 | Invalid password lockout after five tries | PASS | Same integration test asserts five 401s, locked account and denial of correct password afterward |
| TC03 | First-Year Coordinator calls Year 2 generation | PASS | API returns 403 in `onlyHodCanMutateAndFirstYearCoordinatorCanReadOnlyYearOne` |
| TC04 | Year 2 generation before Year 1 submission | PASS | API returns 409 in `generationUsesHodAllocationAndSubmittingLocksDraftUntilHodReopensIt` |
| TC05 | Sequential generation avoids earlier-year resource slots | PASS | Four-year API submission test checks no cross-year faculty or room slot collisions; generation provenance records earlier versions |
| TC06 | Same-year faculty, room and division clashes | PASS | `ValidationEngineTest.detectsFacultyRoomAndDivisionClashesUsingSharedClashRule` |
| TC07 | Submit a year with a hard violation | PASS | API test inserts an unavailable slot after generation; E3 fails validation and submit returns 409 |
| TC08 | Submit a valid Year 1 | PASS | API integration verifies valid generation and Year 1 `SUBMITTED` state |
| TC09 | Cross-year clash | PASS | E3 combined-validation test detects the faculty clash and names both years and the slot |
| TC10 | Publish a schedule with a hard violation | PASS | API test inserts an unavailable slot into a submitted schedule; combined validation fails and publish returns 409 |
| TC11 | Reopen and edit Year 1 | PASS | API integration reopens Year 1, regenerates and edits its slot before resubmission |
| TC12 | Revalidate later flagged years | PASS | Same integration flow validates and resubmits Years 2–4 in order, then combined validation passes |
| TC13 | HOD rejects master timetable | PASS | `rejectionReopensSelectedYearAndFlagsLaterSubmissionsForRevalidation` verifies selected and later-year states |
| TC14 | Faculty sees only published own timetable | PASS | API test sees no entries before publication and four linked-faculty entries afterward; browser view showed the faculty workload |
| TC15 | Three generation runs for each pilot year | PASS | `PilotGenerationPerformanceTest`; all 12 CSP runs completed under five minutes |

### TC15 measured solver times (milliseconds)

| Trial | Year 1 | Year 2 | Year 3 | Year 4 |
|---|---:|---:|---:|---:|
| 1 | 3,232 | 2,920 | 2,758 | 2,766 |
| 2 | 3,874 | 2,765 | 2,680 | 2,602 |
| 3 | 2,829 | 2,767 | 2,942 | 2,665 |

**Range:** 2,602–3,874 ms. The earlier browser/API workflow produced feasible results in 12.6–13.8 seconds per year including request, snapshot loading, validation and persistence for its separate local fixture. Both are comfortably within the five-minute pilot limit; neither is a forecast for a larger institutional timetable.

## Requirement status at Checkpoint 5

| Requirement | Status | Evidence / remaining work |
|---|---|---|
| FR-01 | NOT IMPLEMENTED | HOD master-data CRUD and protection of records in use remain pending. |
| FR-02 | PARTIAL | HOD allocation CRUD/versioning and coordinator read scope pass. Department master data and term/calendar constraint management APIs remain pending. |
| FR-03 | PARTIAL | E2/E3 consume and validate availability; faculty-facing availability entry/persistence APIs remain pending. |
| FR-04 | PASS | Sequential Year 1→4 generation with latest allocation and prior-year occupancy/provenance tested. |
| FR-05 | PASS | Preference/balance scoring and relaxation order covered by E2 tests; hard constraints remain mandatory. |
| FR-06 | PASS | E3 detects faculty, room and division clashes, including combined cross-year faculty clashes. |
| FR-07 | PASS | Required hours, workloads, labs, availability and capacity are validated; hard violations block submit. |
| FR-08 | PASS | BCrypt/JWT, lockout, role/subtype scope and Faculty role paths are exercised. |
| FR-09 | PASS | Faculty-only published schedule/workload endpoint and browser path verified. |
| FR-10 | NOT IMPLEMENTED | Faculty change requests and HOD decisions remain stretch scope. |
| FR-11 | PARTIAL | Workflow status and timetables are viewable; master-data views and reports remain pending. |
| FR-12 | PARTIAL | Immutable allocation/year/master versions and provenance are stored; version-history retrieval/comparison remains pending. |
| FR-13 | NOT IMPLEMENTED | Notifications remain stretch scope. |
| FR-14 | PASS | Backend prevents out-of-order generation/submission. |
| FR-15 | PASS | `SUBMITTED` blocks edits; reopen/edit/resubmit works; Faculty can view the published schedule. |
| FR-16 | PASS | Allocation and earlier-year source versions/fingerprints are captured in generation results and persistence. |
| FR-17 | PASS | Combined E3 validation detects cross-year resource conflicts and gates approval/publication. |
| FR-18 | PASS | Reopen/rejection flags descendants; API test covers edit, revalidation and resubmission. |
| FR-19 | PASS | HOD approval and rejection remarks/reopen-year handling are tested. |
| FR-20 | PARTIAL | Hard-invalid combined schedule blocks publication. Stale-fingerprint rejection has a publish freshness gate but still needs a dedicated mutation-race integration scenario. |
| NFR-01 | PASS | Twelve CSP solver runs measured below five minutes; local end-to-end API workflow also remained within the cap. |
| NFR-02 | PASS | E3 clean and seeded-clash cases pass without false positives in the tested fixture. |
| NFR-03 | PASS | Lockout and backend role/subtype authorization checks pass. |
| NFR-04 | PASS (manual) | After sign-in and default term selection, Faculty opens timetable/workload with one UI action. |
| NFR-05 | PARTIAL | Reference checks, unique constraints, invalid-edit rejection and concurrent allocation versioning pass; concurrent competing timetable edits need a dedicated race test. |
| NFR-06 | NOT VERIFIED | A 360 px viewport and cross-browser compatibility matrix were not run. |
| NFR-07 | PARTIAL | Workflow audit writes are implemented; audit read/report and dedicated audit assertions remain pending. |
| NFR-08 | PARTIAL | Repeatable-read snapshots and source-version provenance pass; generation-vs-mutation race test remains pending. |

## Uncovered acceptance work

- TC06 is currently an E3 engine test rather than a separate authenticated API scenario that injects a clash.
- TC09 is an E3 combined-validation test; the clean four-year API flow separately confirms the generator avoids resource overlap.
- Run browser checks at 360 px and against the required browser matrix.
- Add API/UI management for core department master data, term calendars and faculty availability.
- Add audit/version history retrieval and dedicated tests for audit contents, stale fingerprints and concurrent timetable edits.
- Re-run performance after institutional subject/division allocations and real availability/preferences are supplied.

The pilot defaults and synthetic distribution remain configurable assumptions. The daily one-session-per-subject soft constraint remains stretch work. This report does not mark untested requirements as passed.
