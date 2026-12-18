# Phase 7 System Test Report — Checkpoint 5

**Run date:** 2026-12-12 (Asia/Calcutta)
**Build:** Java 25.0.1, Spring Boot 3.5.16, Maven Wrapper 3.10.1, MySQL 8.4.13
**Result:** `.local-tools/apache-maven-3.10.1/bin/mvn.cmd -f backend/pom.xml test` — BUILD SUCCESS; 55 tests, 0 failures, 0 errors, 0 skipped; Maven total time 40.956 seconds. The focused faculty approval class passed 6 tests in 2.682 seconds. `node --check backend/src/main/resources/static/app.js` and `git diff --check` also passed (rerun at this checkpoint).
**Test schemas:** MySQL `faculty_timetable_test`; integration tests create unique departments and roll back their transactions.
**Performance scope:** TC15 runs the actual E2 CSP solver on a 30-subject catalog (8/8/7/7 by year), one 3-period HOD allocation per target year, one division, eight pilot rooms, four faculty with 20-period maxima, and earlier-year occupied slots. These are synthetic pilot inputs, not institutional load data. Timings are solver elapsed milliseconds and exclude HTTP and database I/O.

## TC01–TC24 results

| Test | Scenario | Result | Evidence |
|---|---|---|---|
| TC01 | Valid login | PASS | `AllocationAuthorizationIntegrationTest.loginIssuesBearerTokenAndLocksAfterFiveFailedPasswords`; local browser sign-ins for HOD, both coordinator types and Faculty |
| TC02 | Invalid password lockout after five tries | PASS | Same integration test asserts five 401s, locked account and denial of correct password afterward |
| TC03 | First-Year Coordinator calls Year 2 generation | PASS | API returns 403 in `onlyHodCanMutateAndFirstYearCoordinatorCanReadOnlyYearOne` |
| TC04 | Year 2 generation before Year 1 submission | PASS | API returns 409 in `generationUsesHodAllocationAndHodCanReopenSubmittedYear` |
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
| TC15 | Three generation runs for each pilot year | PASS | `PilotGenerationPerformanceTest`; all 15 measured CSP runs completed under five minutes |
| TC16 | Configured room type and consecutive-period blocks | PASS | E2 generator test schedules a two-period block; E3 test accepts a complete block and rejects separated single periods; TC05 integration continues to pass with the enriched schema |
| TC17 | HOD term-calendar management and faculty preference cleanup | PASS | API tests cover shared calendar settings/breaks/period times, overlapping-time rejection, role denial, out-of-range preference protection, schedule/publication invalidation and faculty removal of own preferences |
| TC18 | Year-scoped resource report | PASS | API test confirms database-backed faculty/room assigned counts, room schedule, availability entries and denial outside the First-Year Coordinator's scope |
| TC19 | Grid options and access scope | PASS | API test reads divisions and faculty workload values for a coordinator and confirms a Faculty account is denied |
| TC20 | Manual consecutive-session assignment, edit and clear | PASS | MySQL API test saves a two-period assignment, moves the whole block, verifies both rows persisted, and clears the entire session block |
| TC21 | Assignment options show slot availability | PASS | Focused MySQL API test verifies selected-slot faculty unavailable status, assigned workload, and current room occupant |
| TC22 | Draft E3 completeness and allocation membership | PASS | E3 unit test confirms draft partial hours remain editable, final validation requires full hours, and unallocated subjects fail immediately |
| TC23 | Coordinator edits a submitted year | PASS | MySQL integration test confirms first slot edit reopens the year, flags later submissions, invalidates publication and writes an audit event |
| TC24 | HOD resets active timetables for manual assignment | PASS | MySQL integration test confirms active entries clear, all years return to `IN_PROGRESS`, publication resets, immutable version entries remain, and coordinators are denied |

### TC15 measured solver times (milliseconds)

| Trial | Year 1 | Year 2 | Year 3 | Year 4 |
|---|---:|---:|---:|---:|
| 1 | 1,064 | 707 | 650 | 620 |
| 2 | 734 | 687 | 665 | 618 |
| 3 | 738 | 688 | 643 | 608 |

| 4 (2026-11-25) | 1,076 | 821 | 762 | 697 |
| 5 (2026-11-25) | 808 | 773 | 721 | 702 |
| 6 (2026-11-25) | 799 | 771 | 843 | 742 |
| 7 (2026-11-25) | 1,077 | 800 | 757 | 712 |
| 8 (2026-11-25) | 894 | 778 | 726 | 696 |
| 9 (2026-11-25) | 808 | 787 | 718 | 711 |
| 10 (2026-11-25) | 1,125 | 902 | 772 | 710 |
| 11 (2026-11-25) | 825 | 752 | 783 | 725 |
| 12 (2026-11-25) | 807 | 765 | 736 | 720 |
| 13 (2026-11-25) | 1,199 | 803 | 740 | 700 |
| 14 (2026-11-25) | 835 | 777 | 729 | 681 |
| 15 (2026-11-25) | 850 | 769 | 738 | 713 |
| 16 (2026-11-25) | 1,202 | 844 | 741 | 671 |
| 17 (2026-11-25) | 812 | 776 | 731 | 687 |
| 18 (2026-11-25) | 808 | 760 | 745 | 699 |

**Latest run range (2026-11-25):** 671–1,202 ms. The earlier browser/API workflow produced feasible results in 12.6–13.8 seconds per year including request, snapshot loading, validation and persistence for its separate local fixture. Both are comfortably within the five-minute pilot limit; neither is a forecast for a larger institutional timetable.

## Requirement status at Checkpoint 5

### Faculty account approval security checks

| Scenario | Result | Evidence |
|---|---|---|
| Institutional email, employee ID and full-name match is required before registration | PASS (implementation) | Registration service matches all supplied identity fields against the HOD-created faculty master record; integration flow exercises the matching case |
| Email OTP verification does not activate account; password setup leaves it pending | PASS | Registration/verification/password flow remains unable to sign in until HOD approval |
| Pending account token cannot call protected `/api/auth/me` | PASS | Test issues a JWT for the newly created pending user and verifies 401 |
| HOD approval activates account and records reviewer; rejection records reviewer, time and reason | PASS | Approval and rejection integration paths assert persisted status and decision metadata |
| Only ADMIN_HOD can view/decide approvals | PASS | Faculty and coordinator receive 403; HOD succeeds |
| OTP expires, is single-use, is rate-limited on resend, invalidates the old code, and locks after five bad attempts | PASS | Expiry, replay, cooldown, replacement and attempt-limit integration scenarios |
| Faculty password reset uses OTP without another HOD decision | PASS | Existing active faculty reset path verifies old password denied and new password accepted |
| SMTP notification reaches a real mailbox after HOD decision | NOT VERIFIED | SMTP credentials and delivery environment are not configured in this test run; development outbox is used |

### Timings from the latest run

| Test class | Tests | Elapsed |
|---|---:|---:|
| AllocationVersionServiceIntegrationTest | 3 | 6.621 s |
| PilotGenerationPerformanceTest | 1 | 14.930 s |
| TimetableGeneratorTest | 9 | 1.040 s |
| ValidationEngineTest | 11 | 0.039 s |
| AllocationAuthorizationIntegrationTest | 24 | 12.200 s |
| FacultyAccountApprovalIntegrationTest | 6 | 2.682 s |
| HealthEndpointIntegrationTest | 1 | 0.032 s |

Latest synthetic pilot solver runs: Year 1 1,252–1,715 ms; Year 2 1,187–1,269 ms; Year 3 1,122–1,395 ms; Year 4 1,022–1,206 ms. All measured runs remain under five minutes; inputs are synthetic and not an institutional performance forecast.

| Requirement | Status | Evidence / remaining work |
|---|---|---|
| FR-01 | PARTIAL | HOD directory supports faculty, subject, division and room create/edit/activate/deactivate, search and filters, with role-scoped API integration coverage. Protection of all referenced records and full browser acceptance remain pending. |
| FR-02 | PARTIAL | HOD allocation CRUD/versioning, department master-data directory, shared working-day/period/clock-time/break settings and coordinator read scope are implemented. Workload and room-availability configuration remain pending. |
| FR-03 | PASS (API) | Faculty preference/unavailable slot read/write/removal is role-scoped, persisted and integration-tested; E2/E3 consume and validate availability. Full browser acceptance remains pending. |
| FR-04 | PASS | Sequential Year 1→4 generation with latest allocation and prior-year occupancy/provenance tested. |
| FR-05 | PASS | Preference/balance scoring and relaxation order covered by E2 tests; hard constraints remain mandatory. |
| FR-06 | PASS | E3 detects faculty, room and division clashes, including combined cross-year faculty clashes. |
| FR-07 | PASS | Required hours, workloads, configured room types/consecutive blocks, labs, availability and capacity are validated; hard violations block submit. |
| FR-08 | PASS (API) | BCrypt/JWT, lockout and role/subtype scope are exercised. Faculty registration now requires institutional master-record match, email OTP and password setup, then remains pending until ADMIN_HOD approval; pending and rejected accounts cannot log in. Browser role sign-ins were previously verified. |
| FR-09 | PASS | Faculty-only published schedule/workload endpoint and browser path verified. |
| FR-10 | NOT IMPLEMENTED | Faculty change requests and HOD decisions remain stretch scope. |
| FR-11 | PARTIAL | HOD dashboard, master-data directory, timetable history/audit retrieval, and year-scoped faculty/room resource reports are implemented; report export remains pending. |
| FR-12 | PARTIAL | Immutable allocation/year/master versions and provenance are stored; submitted-version and audit-event history can be retrieved. Side-by-side comparison remains pending. |
| FR-13 | PARTIAL | Faculty registration and password-reset OTP plus approval/rejection notification paths are implemented. Real SMTP delivery is not verified without SMTP credentials. Timetable event notifications remain stretch scope. |
| FR-14 | PASS | Backend prevents out-of-order generation/submission. |
| FR-15 | PASS | Coordinator edits to a submitted year automatically reopen it, mark later submissions for revalidation, invalidate publication and require E3 validation/resubmission; Faculty can view the published schedule. |
| FR-16 | PASS | Allocation and earlier-year source versions/fingerprints are captured in generation results and persistence. |
| FR-17 | PASS | Combined E3 validation detects cross-year resource conflicts and gates approval/publication. |
| FR-18 | PASS | Reopen/rejection flags descendants; API test covers edit, revalidation and resubmission. |
| FR-19 | PASS | HOD approval and rejection remarks/reopen-year handling are tested. |
| FR-20 | PARTIAL | Hard-invalid combined schedule blocks publication. Stale-fingerprint rejection has a publish freshness gate but still needs a dedicated mutation-race integration scenario. |
| NFR-01 | PASS | Twelve CSP solver runs measured below five minutes; local end-to-end API workflow also remained within the cap. |
| NFR-02 | PASS | E3 clean and seeded-clash cases pass without false positives in the tested fixture. |
| NFR-03 | PASS (API) | Lockout, backend role/subtype authorization, pending-account protected API denial, and ADMIN_HOD-only account approval checks pass. |
| NFR-04 | PASS (manual) | After sign-in and default term selection, Faculty opens timetable/workload with one UI action. |
| NFR-05 | PARTIAL | Reference checks, unique constraints, invalid-edit rejection and concurrent allocation versioning pass; concurrent competing timetable edits need a dedicated race test. |
| NFR-06 | NOT VERIFIED | A 360 px viewport and cross-browser compatibility matrix were not run. |
| NFR-07 | PARTIAL | Workflow/calendar audit writes and HOD history retrieval are implemented; full reason coverage and broader audit reporting remain. |
| NFR-08 | PARTIAL | Repeatable-read snapshots and source-version provenance pass; generation-vs-mutation race test remains pending. |

## Uncovered acceptance work

- TC06 is currently an E3 engine test rather than a separate authenticated API scenario that injects a clash.
- TC09 is an E3 combined-validation test; the clean four-year API flow separately confirms the generator avoids resource overlap.
- Run browser checks of the new calendar/resource report screens, at 360 px and against the required browser matrix.
- The interactive grid and click-to-assign API flow now pass MySQL integration tests. The new authenticated grid screen itself still needs a browser acceptance pass; the local 8080 process was already running as Java PID 23020 and was left untouched.
- Configure remaining workload/room constraints; add dedicated tests for stale fingerprints and concurrent timetable edits. Period clock times now persist and display in coordinator timetable headers.
- Expand audit-history reason coverage and add side-by-side version/report exports.
- Re-run performance after institutional subject/division allocations and real availability/preferences are supplied.

The pilot defaults and synthetic distribution remain configurable assumptions. The daily one-session-per-subject soft constraint remains stretch work. This report does not mark untested requirements as passed.
