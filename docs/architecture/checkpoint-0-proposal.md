# Checkpoint 0: Architecture and Design Proposal

Labels: **DOCUMENTED** = in supplied source/specification; **OWNER DECISION** = already confirmed by the owner in the master spec; **ASSUMPTION/RECOMMENDATION** = proposal, not an institutional fact.

## Project understanding

**DOCUMENTED:** Build one database-connected scheduling application with four logical engines in a single Spring Boot modular monolith. E1 owns normalized data, constraints, snapshots and persistence. E2 is a pure Java CSP generator. E3 independently validates entries through object-oriented rules. E4 applies permissions and is the only orchestrator across E1/E2/E3. The workflow is sequential: Year 1 → 2 → 3 → 4 → combined validation → HOD approval → publication. Faculty view their own published combined timetable and manage their own availability/preferences.

**OWNER DECISION:** Scope data by department (seed CSE only); divisions per year configurable with the specified division-management exception; availability is core; rooms are shared across divisions in a department; audit is core. Pilot sizing is 25 faculty, 30 subjects total across four years, 8 rooms (3 labs and 5 classrooms), 5 days, 7 periods, four divisions/year, and a temporary 20 teaching periods/faculty/week maximum. These dataset values are configurable pilot assumptions, not confirmed institutional facts. Subject allocations by term/year/division are configurable and HOD-managed. Coordinators read/use only the latest approved allocation versions for their permitted years.

## Environment and stack

**DOCUMENTED (Phase 0 observation, updated in Phase 1):** Windows 10 build 26200, Java 25.0.1 LTS. System Maven and Git are unavailable. Maven 3.10.1 is now provided by the project wrapper. A portable MySQL Community Server 8.4.13 is provisioned under ignored `.local-tools/`, bound to localhost; development and test schemas are available. XAMPP MariaDB 10.4.32 remains unused.

**OWNER DECISION (confirmed 2026-11-20):** Use MySQL 8.x. Do not silently substitute MariaDB. XAMPP MariaDB 10.4.32 is a different database; ask before changing the decision. Phase 1 verified a live connection to the portable MySQL server through Spring Boot and the integration tests.

**OWNER DECISION (confirmed 2026-11-20):** HOD alone creates/views/updates/deletes subject allocations and required weekly hours for each term/year. First-Year Coordinator reads Year 1 approved allocations; All-Year Coordinator reads Years 2–4. Coordinators cannot modify allocations but may edit generated timetable entries for their permitted years before submission, with E3 validation. HOD corrections create a new allocation revision. No coordinator allocation write endpoint is allowed.

**ASSUMPTION/RECOMMENDATION (used to proceed after owner said “continue”):** Each valid HOD allocation save is immediately approved as a new immutable revision and supersedes the previous revision. No additional approve action is introduced unless the owner later asks for it. This avoids an unrequested workflow step while preserving the exact latest-approved version used for generation.

**DOCUMENTED:** Java 17+, Spring Boot 3.x, Maven, Spring Web/Data JPA/Security 6/Validation, jjwt + BCrypt, MySQL, HTML/CSS/vanilla JS, JUnit 5, Spring Boot Test and MockMvc. Do not make four apps or add a frontend framework.

**ASSUMPTION/RECOMMENDATION:** Retain the proposed `backend/` one-module layout with packages `e1`, `e2`, `e3`, `e4`, plus common/config. E1 has no engine dependency. E2/E3 use plain DTO/domain data and no JPA. E4 `WorkflowService` alone orchestrates the required role → stage → snapshot → generate → validate → save → audit order. Keep controllers thin and return DTOs.

## Proposed database design

**ASSUMPTION/RECOMMENDATION:** Department is the tenant root; term owns year schedules and shared day/period coordinates. Use surrogate PKs, department-scoped natural unique keys, foreign keys, CHECKs, lookup indexes, UTC timestamps and immutable versions. `database/schema.sql` is authoritative; Hibernate uses `ddl-auto=validate`.

Tables and relationships:

- `department` 1—many `semester_term`, `users`, `faculty`, `subject`, `division`, `room`.
- `users` has role, coordinator subtype, failed-login count, lock flag; faculty optionally links to user. `faculty_term_config` stores each faculty's maximum weekly hours across all years.
- `subject` stores THEORY/LAB and year 1–4; `division` is department/year scoped; `room` stores CLASSROOM/LAB and capacity. `faculty_subject_eligibility` joins faculty/subject.
- `term_year_config` stores days/period count; `division_subject` stores required weekly hours; `non_teaching_period` blocks slots; `faculty_availability` stores UNAVAILABLE/PREFERRED for term/day/period.
- `academic_allocation_version` stores immutable, numbered revisions per term/year with APPROVED/SUPERSEDED state, author, timestamps and fingerprint. `division_subject_allocation` stores division/subject/weekly-hour rows per revision. Every valid HOD CRUD request copies the current approved allocation, applies the change, validates and freezes a new approved revision, superseding the previous revision. Removal is represented by absence from the new snapshot, preserving history.
- `year_timetable` has status/current version/fingerprint/optimistic `@Version`; `timetable_entry` has division/subject/faculty/room/day/period. Enforce unique `(year_timetable_id, division_id, day, period)`, `(year_timetable_id, faculty_id, day, period)`, `(year_timetable_id, room_id, day, period)`.
- `timetable_version` + `timetable_version_entry` are immutable submitted snapshots. `generation_run` + `generation_run_source_year` record run and source versions/fingerprints. `validation_run`, `validation_run_year`, `violation` store validation results and freshness.
- `generation_run` also records the exact `academic_allocation_version_id` and allocation fingerprint used. A generation request takes no client-selected revision: E1 returns the latest approved allocation. Before saving, E4/E1 rechecks that allocation and earlier-year source versions remain current; mismatch marks the run STALE and discards entries.
- `master_timetable`, immutable `master_version`, `approval_record` (+ years reopened), append-only `audit_log`. `notification` and `change_request` are stretch tables.

Use department-scoped unique keys for codes/logins; unique `(term_id,year_no)`, `(faculty_id,term_id)`, eligibility pair, availability slot, `(division_id,subject_id)` and non-teaching term/day/period. CHECK valid year/positive hours/capacity/day/period and legal enumerated values. Index FK columns and common lookups by `(term_id,status)`, `(faculty_id,term_id)`, `(room_id,term_id)`, `(run_id,year_no)`. Cross-year resource clashes are not DB unique keys; E3 reports them. Deletion of referenced master data is refused.

```mermaid
erDiagram
  DEPARTMENT ||--o{ SEMESTER_TERM : owns
  DEPARTMENT ||--o{ USERS : scopes
  DEPARTMENT ||--o{ FACULTY : employs
  DEPARTMENT ||--o{ SUBJECT : offers
  DEPARTMENT ||--o{ DIVISION : has
  DEPARTMENT ||--o{ ROOM : owns
  USERS ||--o| FACULTY : identity
  FACULTY ||--o{ FACULTY_TERM_CONFIG : capacity
  SEMESTER_TERM ||--o{ FACULTY_TERM_CONFIG : configures
  SEMESTER_TERM ||--o{ TERM_YEAR_CONFIG : configures
  TERM_YEAR_CONFIG ||--o{ NON_TEACHING_PERIOD : blocks
  SUBJECT ||--o{ DIVISION_SUBJECT : required
  DIVISION ||--o{ DIVISION_SUBJECT : studies
  FACULTY ||--o{ FACULTY_SUBJECT_ELIGIBILITY : eligible
  SUBJECT ||--o{ FACULTY_SUBJECT_ELIGIBILITY : taught_by
  FACULTY ||--o{ FACULTY_AVAILABILITY : declares
  SEMESTER_TERM ||--o{ FACULTY_AVAILABILITY : scopes
  SEMESTER_TERM ||--o{ YEAR_TIMETABLE : contains
  YEAR_TIMETABLE ||--o{ TIMETABLE_ENTRY : current_draft
  YEAR_TIMETABLE ||--o{ TIMETABLE_VERSION : versions
  TIMETABLE_VERSION ||--o{ TIMETABLE_VERSION_ENTRY : freezes
  GENERATION_RUN ||--o{ GENERATION_RUN_SOURCE_YEAR : reads
  VALIDATION_RUN ||--o{ VALIDATION_RUN_YEAR : validates
  VALIDATION_RUN ||--o{ VIOLATION : reports
  SEMESTER_TERM ||--o| MASTER_TIMETABLE : combines
  MASTER_TIMETABLE ||--o{ MASTER_VERSION : versions
  MASTER_TIMETABLE ||--o{ APPROVAL_RECORD : decisions
  USERS ||--o{ AUDIT_LOG : performs
  DIVISION ||--o{ TIMETABLE_ENTRY : scheduled
  SUBJECT ||--o{ TIMETABLE_ENTRY : teaches
  FACULTY ||--o{ TIMETABLE_ENTRY : assigned
  ROOM ||--o{ TIMETABLE_ENTRY : hosted
```

## States, versions and snapshots

**DOCUMENTED:** Year states are exactly `NOT_STARTED`, `IN_PROGRESS`, `SUBMITTED` (locked), `REOPENED`, `REVALIDATION_REQUIRED`; master states are `NOT_READY`, `VALIDATION_FAILED`, `AWAITING_HOD_APPROVAL`, `APPROVED`, `PUBLISHED`. Rejection is an approval record then `NOT_READY`. Fresh validation binds every year's version and fingerprint and requires all years SUBMITTED.

**DOCUMENTED:** Generate year N only when every earlier year is SUBMITTED. Read the latest submitted versions in one REPEATABLE READ transaction and record each source version/fingerprint. Draft states never enter snapshots. Recheck source versions before save; mismatch marks run STALE and discards output. Submitting requires fresh clean E3 validation and creates an immutable version. The first saved change after reopening flags every later submitted year and stales combined validation in that same transaction. Revalidation is explicit and year ordered. Publish reports every blocking reason.

**ASSUMPTION/RECOMMENDATION:** Fingerprint canonical sorted entries with SHA-256; audit in the same transaction as workflow transition; optimistic locking gives first-writer-wins draft edits. Exact immutable snapshot FK/delete strategy to be finalized with the DDL.

## Shared interfaces

**DOCUMENTED:** Define and document `ConstraintSnapshot`, `TimetableEntryDto`, `GenerationResult`, `ValidationReport`, `ViolationDto`, `WorkflowStatusDto`, `ApiError` before engine implementation. Proposed field-level contracts are in `architecture/interfaces.md`.

## CSP model and relaxation

**DOCUMENTED + OWNER DECISION:** Variable is each `(subject, division, kth weekly hour)`; domain is `(faculty, room, day, period)`. One teacher per subject/division across its sessions. Remove earlier-year occupied slots before search. Hard rules: eligibility, unavailable times (owner confirmed E3 also validates these), faculty/room/division clash, LAB-only room, capacity, exact hours, max cumulative workload and no non-teaching periods. Theory blocks are one period and the same theory subject cannot occupy adjacent periods in one division/day; lab sessions use three consecutive periods. Use backtracking, forward checking, MRV/degree tie-break, symmetry breaking, preferred-slot/light-load value ordering, randomized ordering among equally ranked candidates, occupancy bitsets, nodes/backtracks/duration logs. Precheck eligibility/capacity; no solution reports blockers and saves nothing; total generation time is capped at five minutes and timeout saves nothing. Async 202 with run ID; one running job per term/year; stale source versions discard at save.

**OWNER DECISION (confirmed 2026-11-20):** Follow the workbook order: first attempt to satisfy all hard and soft constraints; then relax faculty preferences; then relax workload balance. Never relax hard constraints. Internal stage budgets must fit within the total five-minute generation cap. Score remains `2 × preference matches − population variance`; bounded improvement can use only the remaining total budget. Theory periods of a subject cannot be adjacent within the same division/day; labs use three-period blocks.

Suggested implementation structures: occupancy bitsets by resource/day/period; assignment array; domain bitsets; reversible domain trail; subject/division teacher binding; cumulative faculty load initialized from submitted earlier years; deterministic ordering for understandable/repeatable demonstrations.

## Pilot feasibility

**OWNER DECISION + arithmetic:** 8 × 5 × 7 = **280 room-periods/week**: 3 labs × 35 = **105 lab room-periods**, and 5 classrooms × 35 = **175 classroom room-periods**. At temporary max 20 × 25 faculty = **500 faculty teaching hours/week** aggregate. Four divisions/year would be 16 divisions, and HOD configures division–subject assignments and weekly hours. Coordinators only view/use the current HOD allocation. The previous estimate of 7–8 subjects/division × 3 hours cannot be applied as the owner clarified 30 subjects TOTAL; that distribution was not source-backed. Feasibility depends on configurable subject hours, division counts, lab share, faculty eligibility and availability. At 80–85% room utilization, a planning band is **224–238 total sessions/week**. Lab sessions must fit within 105 weekly lab slots; this does not guarantee they fit at needed days/times. Aggregate faculty capacity at the temporary limits is 500 hours, but eligibility and availability can lower usable capacity.

**ASSUMPTION/RECOMMENDATION:** Keep the total sample subject inventory at 30, assign each subject to a configurable year, and let the HOD configure subject-to-division weekly hours. Do not assume the number of divisions or hours per subject as institutional facts. A sample profile should target at most 224–238 total weekly sessions (80–85% of 280), with no more than 105 lab sessions; room-period arithmetic is only a necessary capacity check, not proof of schedulability.

**OWNER DECISION + pilot calculation:** 25 faculty × 20 hours = 500 weekly faculty hours at the temporary maximum. At the suggested 224–238 session band, aggregate faculty headroom is 44.8–47.6% of that theoretical capacity. The pilot has 3 labs × 35 = 105 lab room-periods and 5 classrooms × 35 = 175 classroom room-periods. Actual lab demand is not known until subject type and required hours are configured. These totals do not account for faculty eligibility or unavailable periods, so the profile must still be checked by preflight and the solver.

## Source cross-check, contradictions and gaps

- **DOCUMENTED conflict:** workbook NFR-08 says `SUBMITTED or LOCKED`; master spec explicitly removes separate LOCKED and defines SUBMITTED as locked. Proposed use: SUBMITTED only.
- **DOCUMENTED priority difference:** workbook marks FR-05 and FR-12 Challenge; master spec makes scoring/relaxation and immutable version storage core-lite. Proposed implement core-lite, with version comparison UI stretch.
- **DOCUMENTED ambiguity:** UC-04 mentions freeze-date failure while master spec makes freeze-date enforcement stretch; core availability remains.
- **OWNER DECISION:** narrow coordinator division-management exception overrides workbook's HOD-only master-data language.
- **OWNER DECISION:** MySQL 8.x, 30 subjects total, HOD-managed year/division allocation, 8 rooms (3 labs/5 classrooms), temporary 20 faculty weekly hours, approved tier ordering and five-minute cap, E3 availability enforcement, and SUBMITTED-as-locked state. Same-day adjacent theory periods are forbidden and lab sessions are three periods. Coordinators are read-only on allocation inputs.
- **ASSUMPTION/RECOMMENDATION:** A valid HOD allocation save is immediately approved as a new immutable version; no separate approve endpoint is required.
- **ASSUMPTION/RECOMMENDATION:** Four divisions/year and other unconfirmed sample quantities are labeled SAMPLE DATA, made configurable, never institutional facts or solver hard-codes.

Converted source docs preserve their full paragraphs/tables and original IDs. Workbook contains FR-01..20, NFR-01..08, UC-01..19; blueprint contains FR-01..20 and TC01–TC15. No other structural contradiction was identified in the initial crosswalk.

## Phase roadmap

1. Phase 0 / Checkpoint 0: analysis, source conversion, architecture, schema, traceability, feasibility, assumptions; stop for approval.
2. Phase 1 / Checkpoint 1: after decisions and tools are ready, Maven foundation, schema and DB connection, runnable app.
3. Phases 2–4 / Checkpoint 2: E1 integrity, E3 rule suite, tiny hand-verifiable E2 CSP first, then prior-year fixed slots and pilot; validate all generated output.
4. Phase 5 / Checkpoint 3: E4 authentication, authorization, ordered workflow, combined validation, approval/publish and API tests.
5. Phase 6 / Checkpoint 4: browser workflows for all roles with real endpoints.
6. Phase 7 / Checkpoint 5: requirement test evidence, TC mapping and measured benchmarks.
7. Phase 8 / Final: setup/user docs, demo script and sample data walkthrough.

No application source code has been created.
