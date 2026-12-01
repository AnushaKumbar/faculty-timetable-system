# Project Progress

Checkpoint 0: **APPROVED by owner on 2026-11-20**. Checkpoints 1–5: **approved by owner (“continue”)**. Phase 8 documentation and demo readiness are prepared; the Final Checkpoint is ready for owner review.

## Phase checklist

- [x] Phase 0: inspect workspace/toolchain, convert source docs, prepare architecture/ER/traceability/feasibility proposal.
- [x] Checkpoint 0: owner approved architecture and supplied decisions (recorded below).
- [x] Phase 1: project foundation, local MySQL 8.4 connection, runnable Spring Boot skeleton, Maven Wrapper, real-DB smoke test.
- [x] Checkpoint 1: owner approved continuation with “continue”.
- [x] Phase 2: E1 versioned allocation snapshot service and MySQL integration tests.
- [x] Phase 3: E3 independent hard-constraint validation and publication gates.
- [x] Phase 4: E2 CSP solver, prior-year occupied slots, relaxation tiers and provenance.
- [x] Checkpoint 2: E1 persistence, integrity, generator and validator suites passed; owner approved continuation.
- [x] Phase 5: E4 JWT/BCrypt, backend role checks, coordinator workflow, combined validation, HOD approval and publication.
- [x] Checkpoint 3: complete backend workflow and authorization tests; owner approved continuation.
- [x] Phase 6: role-based browser workflows and synthetic local pilot data.
- [x] Checkpoint 4: role demo paths verified in browser; owner approved continuation.
- [x] Phase 7: system tests, TC01–TC18 mapping and measured performance.
- [x] Checkpoint 5: requirement-by-requirement results and timings; owner approved continuation.
- [x] Phase 8: beginner-friendly setup, API boundary, local demo walkthrough, traceability and known gaps documented.
- [ ] Final Checkpoint: documentation, build and demo readiness ready for owner review.

## Environment findings

- Windows 10 build 26200; Java 25.0.1 LTS.
- Maven 3.10.1 is provisioned by the checked-in Maven Wrapper (`backend/mvnw.cmd`).
- Git repository is `C:\Users\anush\Downloads\project-docs` on branch `main`. The worktree contains implementation edits and the pre-existing untracked audit archive; no commit was created because those changes are intermixed.
- MySQL Community Server 8.4.13 LTS is provisioned portably under ignored `.local-tools/`, bound only to 127.0.0.1:3306. Separate dev/test databases exist; the dev database contains synthetic local pilot data and the test database is used by transactional integration tests. XAMPP MariaDB 10.4.32 remains unused. MySQL service/account credentials and data are ignored local files.
- Source documents converted to `docs/source/`. Workbook contains FR-01..20, NFR-01..08 and UC-01..19; blueprint contains FR-01..20 and TC01..TC15.

## Phase 2–8 implementation status (Final Checkpoint awaiting owner review)

- E1: HOD allocation mutation service creates immutable numbered approved snapshots, supersedes the prior current snapshot, fingerprints inputs, serializes concurrent updates and writes transactional audit records.
- E2: real backtracking CSP with forward checking and MRV/degree selection; uses HOD allocation snapshots, faculty eligibility/availability, rooms, capacity, labs, and earlier submitted year faculty/room slots. Results record allocation version/fingerprint and earlier-year source versions. Timeout returns no partial output.
- E3: independent hard-rule validator covers faculty/room/division clashes, workloads, required hours, configured room type and consecutive-period blocks, lab rooms, capacity, availability, eligibility, nonteaching periods and calendar bounds. Period clock intervals are HOD-managed display/configuration data. Publication gate rejects stale, incomplete, unapproved or hard-invalid inputs.
- The optional daily subject-session soft rule remains stretch and is not part of the core solver.
- Phase 5 APIs now enforce separate HOD allocation management and coordinator timetable generation/editing. Login uses BCrypt, five failed passwords lock the account, JWT access is stateless, and the current enabled/role/subtype is reloaded on each request. Global API errors share `ApiError`.
- Generation uses a repeatable-read snapshot of the latest approved HOD allocations and earlier submitted year versions, records provenance, checks freshness under row locks before save, verifies feasible output independently with E3, and never saves a partial/stale schedule.
- Coordinator edit, validation and submit routes enforce year scope; submit validates and creates an immutable version before `SUBMITTED`. HOD reopen sets `REOPENED` and flags later submitted years for revalidation. Combined validation, freshness checks, HOD approve/reject, immutable master snapshots and publication are implemented.
- Phase 6 adds the Spring-served browser app at `/` with HOD allocation, master-data and term-calendar management, dashboard/history/review/publication, First-Year and All-Year coordinator allocation viewing/generation/edit/validate/submit and resource reports, plus authenticated faculty availability and published timetable/workload views. Term and calendar endpoints support the UI; editor dimensions and period times come from configuration.
- The opt-in local seed creates synthetic pilot records only: 30 subjects total split 8/8/7/7, one division per year, one 3-period HOD allocation per year for a compact CSP demonstration, 8 rooms (5 classrooms, 3 labs), and four faculty with configurable 20-period maximum. Credentials remain in ignored `application-local.properties`; seed is disabled in example configuration and tests.

## Requirement status

`SYSTEM_TEST_REPORT.md` contains TC01–TC18 outcomes, the FR/NFR status matrix, measured solver times and remaining acceptance gaps. `REQUIREMENTS_STATUS.md` retains requirement and use-case traceability. Remaining work includes clock-time/other resource constraints, exports/comparison, browser acceptance for the newer calendar/resource views, and additional mutation-race coverage.

## Command results

- `java -version`: OpenJDK/Java runtime 25.0.1 LTS.
- Local Maven 3.10.1 archive SHA-512 matched Apache's published checksum; `backend/mvnw.cmd -version` reported Maven 3.10.1 and Java 25.0.1.
- `mvn -f backend/pom.xml -DskipTests validate`: BUILD SUCCESS.
- MySQL ZIP MD5 matched the official download page; `mysqld.exe --version`: MySQL 8.4.13.
- Local MySQL initialization: first invocation failed due malformed PowerShell argument construction; corrected invocation completed with exit code 0. MySQL account query returned 8.4.13 and both `faculty_timetable_dev` and `faculty_timetable_test`.
- `backend/.\mvnw.cmd -B clean verify`: BUILD SUCCESS; Tests run: 1, Failures: 0, Errors: 0, Skipped: 0. Smoke test queries MySQL through MockMvc on the real test schema.
- Spring Boot test context started successfully; `GET /api/health` returned status UP, database MySQL, version 8.4.13.
- `git status --short --branch`: failed, current folder is not a Git repository.
- XAMPP `mysqld.exe --version`: MariaDB 10.4.32.
- Maven Central dependency downloads succeeded. Initial download took about 2m44s for full `clean verify`.
- Source conversion: both DOCX files converted with python-docx; 116/44 paragraphs/tables for workbook and 359/92 for blueprint.
- E1 integration tests cover mutation versioning/history, duplicate and wrong-year rejection, and concurrent update serialization against MySQL 8.4.13.
- E3 unit suite: 8 tests for hard constraints, cross-year conflicts and publication gates.
- E2 unit suite: 7 tests for exact hours, independent E3 verification, prior-year occupied resources, prechecks, preference/balance relaxation, score calculation and timeout without partial output.
- `backend/.\mvnw.cmd -B clean verify` at Checkpoint 2: BUILD SUCCESS; 19 tests, 0 failures, 0 errors, 0 skipped.
- `backend/.\mvnw.cmd -B -Dtest=AllocationAuthorizationIntegrationTest test`: BUILD SUCCESS; 10 tests, 0 failures, 0 errors, 0 skipped, including wrong-subtype generation denial, violation gates, reopen/edit/revalidation, and Faculty visibility.
- `backend/.\mvnw.cmd -B -Dtest=PilotGenerationPerformanceTest test`: BUILD SUCCESS; 1 benchmark test, 12 CSP runs (3 sequential runs per year), all feasible and under the 300-second cap.
- `backend/.\mvnw.cmd -B clean verify` at Checkpoint 5: BUILD SUCCESS; 30 tests, 0 failures, 0 errors, 0 skipped. Mockito/JVM dynamic-agent notices remain.
- Final post-documentation `backend/.\mvnw.cmd -B clean verify`: BUILD SUCCESS; 30 tests, 0 failures, 0 errors, 0 skipped; total build time 54.772 seconds.
- Browser verification: HOD viewed allocations; First-Year Coordinator viewed HOD allocation, generated, edited, validated and submitted Year 1; All-Year Coordinator generated and submitted Years 2, 3 and 4 sequentially with prior-year source provenance; HOD combined-validated, approved and published; Faculty saw the published schedule and 3/20 workload.
- Live backend checks: First-Year Coordinator PUT against the HOD allocation endpoint returned HTTP 403; term/year config endpoint returned 5 working days and 7 periods for the configured local pilot.
- At Checkpoint 5, `docs/SYSTEM_TEST_REPORT.md` recorded TC01–TC15 with an E2 solver elapsed range of 2,602–3,874 ms; the separate browser/API workflow measured 12.6–13.8 seconds per year including service work. The 2026-11-24 report includes TC16 and the latest run below.
- Latest continuation verification (2026-11-24): from `backend`, `.\mvnw.cmd -B clean verify` — BUILD SUCCESS; 44 tests, 0 failures, 0 errors, 0 skipped, including 12 performance runs. `node --check src/main/resources/static/app.js` passed. Latest E2 pilot solver elapsed range: 608–1,064 ms.
- Additional master-data, HOD history/dashboard and faculty availability integration tests passed. MySQL 8.4.13 accepted test connections; local ports 3306 (MySQL) and 8080 (app) were listening.
- The V2 master-data and V3 term-period-time migrations were applied to both local dev and test schemas. New databases initialized from current `database/schema.sql` already have these fields/tables; do not apply those migrations to them. V3 creates period-time rows empty; enter actual institutional times through the HOD screen.

## Owner decisions recorded (2026-11-20)

1. MySQL 8.x selected; MariaDB needs renewed approval before substitution.
2. 30 subjects total across four years; year/division allocations are configurable and HOD-managed. Coordinators read only the latest approved allocations for their permitted years.
3. Relaxation order: all hard and soft constraints, then faculty preferences, then workload balance. Hard constraints never relax. Total generation cap five minutes. One session per subject/day/division is stretch.
4. E3 must enforce faculty unavailable slots.
5. SAMPLE DATA assumptions: 8 rooms (3 labs, 5 classrooms), 20 teaching periods/week/faculty; all configurable.
6. `SUBMITTED` is locked; reopen to `REOPENED`; after successful revalidation and resubmission return to `SUBMITTED`.
7. HOD-only allocation management confirmed: coordinators read the latest approved year allocations and may edit generated timetable entries only.

## Current checkpoint / owner action

No open infrastructure blocker remains. XAMPP MariaDB remains unused. No Windows service or system-wide Maven installation was added; portable toolchain, MySQL files/data, and credentials are ignored local files. The Final Checkpoint is ready for owner review. The local app is available at `127.0.0.1:8080`; stop its Maven run with Ctrl+C when finished. Remaining acceptance gaps are listed in `SYSTEM_TEST_REPORT.md` and do not get marked complete by this documentation checkpoint.

Allocation-version implementation uses the explicit assumption that each valid HOD save becomes the latest approved immutable version in one transaction; it does not add an extra approval step. This was selected to proceed after “continue”; the owner can revise it if needed.

- Continued after Final Checkpoint: term config API now returns saved period clock times and coordinator timetable headers display them when configured. Focused AllocationAuthorizationIntegrationTest: 20/20 passed. After UI/API wiring, clean verify: 44/44 tests passed; Node syntax check passed; git diff --check found no whitespace errors (only Git LF-to-CRLF notices).
- Continued on 2026-11-25: added database-backed division/faculty/room/all timetable views, clickable create/edit cells, editable day/period selectors, period times and break cells, workload/availability-aware faculty choices, room occupancy labels, and consecutive-session create/edit/clear. E3 draft validation allows incremental hours, still enforces allocation membership and slot rules, and full year validation gates submission. Browser acceptance of the authenticated grid remains pending.
- Final continuation verification on 2026-11-25: `mvnw.cmd -B clean verify` completed with BUILD SUCCESS (47 tests, 0 failures/errors/skips; 36.650 seconds). Node syntax check and `git diff --check` passed. The latest three CSP trials ranged 710–1,125 ms across the four years. Authenticated browser acceptance remains outstanding.
- Owner-requested workflow update on 2026-11-25: coordinators can now edit a submitted year; the first slot change reopens it, flags later submissions for revalidation and invalidates publication. Added a HOD-only transactional all-year reset route that clears active timetable slots while preserving allocations and immutable timetable/audit history. Verification: `mvnw.cmd -B clean verify` BUILD SUCCESS, 49 tests, 0 failures/errors/skips, 38.242 seconds; latest CSP trials ranged 681–1,199 ms. Confirmation is pending before resetting the 12 active LOCAL-DEMO-2026S1 slots.
- UI refinement on 2026-11-25: replaced the timetable assignment dialog's ungrouped inline controls with a responsive, labeled form, time/resource sections, readable selectors, close control, scrollable body and fixed action footer. `mvnw.cmd -B verify` passed 49 tests in 32.239 seconds; `node --check` and `git diff --check` passed. Latest CSP trials ranged 671–1,202 ms. The already-open assignment form was not reloaded, to avoid dropping any unsaved entry.
