# Miniproject_S1_Workbook

> Converted from the supplied DOCX. Source terminology and requirement IDs are retained; this is a text conversion, not a rewrite.

S1 FUNCTIONAL REQUIREMENTS ENGINEERING

Detailed Engine Decomposition & Requirements Workbook

Common Team Information

| Field | Student Entry |
| --- | --- |
| Team No. | 13 |
| Project Theme / Title | Theme 3 — Constraint-Based Faculty Timetable Scheduling System |
| Guide Name | Prof. Vaishali Parab |
| Date Prepared | 3 November 2026 |

| Sl. No. | SRN | Student Name |
| --- | --- | --- |
| 1 | 02FE24BCS104 | Riya Lohar |
| 2 | 02FE24BCS081 | Anusha Kumbar |
| 3 | 02FE24BCS089 | Nityashri Dhundi |
| 4 | 02FE24BCS067 | Mahesh B |

| SECTION A — DETAILED ENGINE DECOMPOSITION |
| --- |

1. What Students Must Establish Before Writing Requirements

Start from the approved S0 problem, stakeholders, pain points, scope and expected system behaviour. Identify the major technical responsibilities required to make the proposed system work. Group closely related responsibilities into engines that can be independently explained, owned, implemented and tested.

At this point, the engine list is a justified technical decomposition of the approved problem. After the SRS is prepared, students must return to the engine section and add the final requirement IDs supported by each engine. This keeps the decomposition before requirements while preserving traceability.

2. Engine Decomposition Rule

| Step | Student Action | Evidence to Write |
| --- | --- | --- |
| 1. Problem Function | Identify a major system function or technical challenge from S0. | State the function/problem clearly. |
| 2. Responsibility Group | Group functions that need the same technical mechanism, state or control. | Explain why the functions belong together. |
| 3. Technical Responsibility | Convert the group into one precise engineering responsibility. | Write one responsibility statement beginning with “This engine is responsible for…” |
| 4. Engine Boundary | Decide what the engine owns and what it must not own. | List in-scope and out-of-scope responsibilities. |
| 5. Engine Definition | Name the engine based on the technical responsibility, not a screen/layer. | Give engine name, purpose, I/O, state, mechanism, failures and KPI. |
| 6. Ownership | Assign one primary student owner. | Owner must defend the engine end-to-end. |
| 7. Requirement Link | After SRS completion, map FR/NFR IDs to the engine. | Update the requirement mapping fields before Gate 1. |

4. Proposed Engine Summary — Before Requirements

| Engine ID | Proposed Engine Name | Major course Covered | Technical Problem Owned | Primary Responsibility | Primary Student Owner |
| --- | --- | --- | --- | --- | --- |
| E1 | Data & Constraint Configuration Engine | Database Management Systems (DBMS) | Keeping structured data, constraints, year statuses and earlier-year allocations consistent and reusable | This engine is responsible for storing and validating all data and statuses and supplying earlier-year allocations with guaranteed integrity. | Riya Lohar |
| E2 | Timetable Generation Engine | Design and Analysis of Algorithms (DAA) | Searching an NP-hard assignment space for one year's timetable that avoids everything earlier years already use | This engine is responsible for generating one year's hard-constraint-valid timetable with the best achievable soft-constraint score. | Mahesh B |
| E3 | Domain Model & Rule Validation Engine | Object-Oriented Programming (OOP) | Modelling the timetable domain as classes and proving, within and across years, that no hard rule is broken | This engine is responsible for modelling the domain as objects and verifying each year and the combined timetable through rule objects. | Nityashri Dhundi |
| E4 | Access, Workflow & Reporting Engine | Web Technology | Secure, role-based control of the sequential Year 1 → Year 4 workflow, approval and reporting | This engine is responsible for authenticating users, enforcing roles and stage order, running approvals, and presenting views, reports and notifications. | Anusha Kumbar |

| EVIDENCE 1 OF 7 — SOFTWARE REQUIREMENTS SPECIFICATION (SRS)<br>Stage S1 — Functional Requirements Engineering | General, Theme-Independent |
| --- |

1. Functional Requirements (FR)

| FR ID | Description | Priority<br>(Mandatory/Challenge) | Source Need<br>(from S0) |
| --- | --- | --- | --- |
| FR-01 | The system shall let the Admin/HOD create, view, update and delete department, faculty, subject, division, room/lab and year-level (1–4) records, rejecting missing required fields or duplicate identifiers; coordinators and faculty can view only. | Mandatory | S0 4.1 #2, #6 |
| FR-02 | The system shall let the Admin/HOD configure constraints per semester and year: working days, periods per day, each division's subjects and weekly hours, faculty maximum workload (counted across all four years) and room type/capacity. | Mandatory | S0 4.1 #2 |
| FR-03 | The system shall store each faculty member's unavailable and preferred day–period slots per semester and supply them to the generation engine. | Mandatory | S0 4.1 #3, #6 |
| FR-04 | The system shall generate one year's timetable at a time, in the order Year 1 → Year 2 → Year 3 → Year 4, treating the faculty and room slots used by all earlier submitted years as occupied, and satisfying every hard constraint for that year. | Mandatory | S0 4.1 #2 |
| FR-05 | The system shall score generated timetables on preference satisfaction and workload balance and, if no timetable satisfies every soft constraint, relax preferences first, then workload balance, and never relax hard constraints. | Challenge | S0 4.1 #2, #3 |
| FR-06 | The system shall detect every faculty, room and section clash inside one year's timetable and report its type, year, division, day, period and the entities involved. | Mandatory | S0 4.1 #1 |
| FR-07 | The system shall verify each year's timetable for required weekly hours, faculty maximum workload and lab-room use, and shall refuse to submit a year that still has a hard violation. | Mandatory | S0 4.1 #1, #4 |
| FR-08 | The system shall authenticate users with hashed credentials and enforce in the backend four permission sets: Admin/HOD, First Year Coordinator, All-Year Coordinator and Faculty. | Mandatory | S0 5.1 #5 |
| FR-09 | The system shall let Faculty view their own approved timetable, subjects, rooms and weekly workload combined across all four years, read-only. | Mandatory | S0 4.1 #3 |
| FR-10 | The system may let Faculty raise change requests and let the Admin/HOD approve or reject them, following Submitted → Under Review → Approved/Rejected (optional until the guide confirms). | Challenge | S0 4.1 #4 |
| FR-11 | The system shall provide year-wise, division-wise, faculty-wise and room-wise views, the master timetable, and workload, combined-conflict and submission-progress reports. | Mandatory | S0 4.1 #4 |
| FR-12 | The system shall save each submitted year timetable and the master timetable as numbered versions and allow an earlier version to be retrieved. | Challenge | S0 4.1 #5 |
| FR-13 | The system shall notify affected users when a year is submitted or shared, validation fails, the master timetable is approved or published, or a year needs revalidation. | Challenge | S0 4.1 #5 |
| FR-14 | The system shall allow generation of Year N (N ≥ 2) only after Year N−1 is submitted, and shall enforce this in the backend, not only in the screens. | Mandatory | S0 4.1 |
| FR-15 | The system shall let a coordinator submit a year after it passes validation; submission locks the year for editing, and the submitted Year 1 timetable is shared with the All-Year Coordinator. | Mandatory | S0 4.1 |
| FR-16 | The system shall supply the entries of all submitted earlier years to the generator as fixed, occupied faculty and room slots. | Mandatory | S0 4.1 |
| FR-17 | The system shall validate the combined timetable of all four years once all are submitted, detecting cross-year faculty, room/lab and workload violations and reporting the year, division, faculty/room, day and period of each. | Mandatory | S0 4.1 |
| FR-18 | When a submitted year is reopened and modified, the system shall mark every later year REVALIDATION_REQUIRED and the master timetable NOT_READY, and shall re-check (not automatically reject) those years on request. | Mandatory | S0 4.1 |
| FR-19 | The Admin/HOD shall be able to review the four years and the combined validation report, then approve or reject the master timetable with remarks; rejection reopens the years the HOD selects. | Mandatory |          S0 4.1 |
| FR-20 | The system shall block publication of the master timetable while any hard violation exists or the validation result is out of date. | Mandatory | S0 4.1 |

2. Non-Functional Requirements (NFR)

| NFR ID | Description | Category | Measurable Target |
| --- | --- | --- | --- |
| NFR-01 | Generation of one year's timetable shall finish within an acceptable time for a pilot-size year. (Source: S0 4.1 #2) | Performance | ≤ 5 min per year for pilot data (size to be confirmed with college data) |
| NFR-02 | Validation shall not miss hard-constraint clashes, including cross-year clashes, and shall not flag clean timetables. (Source: S0 4.1 #1) | Reliability | 100% of seeded within-year and cross-year clashes detected; 0 false positives on clean data |
| NFR-03 | Passwords shall be stored only as bcrypt hashes and every protected endpoint shall check the user's role and coordinator subtype. (Source: S0 5.1 #5) | Security | 0 protected endpoints reachable with the wrong role or subtype; account locked after 5 failed logins |
| NFR-04 | A faculty member shall be able to reach their own timetable quickly without training. (Source: S0 4.1 #3) | Usability | ≤ 3 clicks from login to personal timetable |
| NFR-05 | The database shall reject invalid references and double-booking inside one year's timetable under concurrent edits. (Source: S0 4.1 #1) | Data integrity | 100% of invalid-reference inserts rejected; 0 duplicate (year timetable, resource, day, period) rows in a 2-user concurrent test |
| NFR-06 | Core screens shall work in common browsers and on phone-size screens without installing software. (Source: S0 4.1 #3) | Compatibility | Latest Chrome, Edge and Firefox; usable at 360 px width |
| NFR-07 | Every status change (submit, reopen, validate, approve, publish) shall be logged with user, time and reason. (Source: S0 4.1 #5) | Auditability | 100% of status changes have an audit entry (user, timestamp, reason) |
| NFR-08 | Generating Year N shall read one consistent snapshot of earlier submitted years, never partly saved data. | Consistency | 0 generation runs use a year whose status is not SUBMITTED or LOCKED in the test set |
| REMINDER: Every requirement must trace back to a need identified in S0, and forward to a design element in S2–S4. | REMINDER: Every requirement must trace back to a need identified in S0, and forward to a design element in S2–S4. | REMINDER: Every requirement must trace back to a need identified in S0, and forward to a design element in S2–S4. | REMINDER: Every requirement must trace back to a need identified in S0, and forward to a design element in S2–S4. |

| EVIDENCE 2 OF 7 — USE CASES / USER STORIES<br>Stage S1 — Functional Requirements Engineering | General, Theme-Independent |
| --- |

1. Use Case / User Story Table

| ID | Actor | Description / User Story | Main Flow | Exception Flow |
| --- | --- | --- | --- | --- |
| UC-01 | All users | As a user, I log in so I reach the screen for my role. | 1) Enter credentials. 2) System verifies the hash. 3) Dashboard for the role and coordinator type opens. | Wrong credentials: error and retry. 5th consecutive failure: account locked. |
| UC-02 | Admin / HOD | As the HOD, I manage faculty, subject, division, room/lab and year records. | 1) Open master data. 2) Add, edit or delete a record. 3) System validates and saves. | Missing field or duplicate ID: rejected. Deleting a record used by a timetable: refused. |
| UC-03 | Admin / HOD | As the HOD, I set periods, each division's subject hours and workload limits for a semester. | 1) Open constraint screen. 2) Enter values. 3) System saves them for the semester and year. | Boundary: maximum workload of 0, or periods beyond the day limit, rejected. |
| UC-04 | Faculty (optional) | As a faculty member, I record the day–periods I am unavailable or prefer. | 1) Open availability form. 2) Choose slots. 3) Submit; system stores them. | Required field blank: blocked. Submission after the freeze date: rejected. |
| UC-05 | First Year / All-Year Coordinator | As a coordinator, I generate my year's timetable using all earlier submitted years. | 1) Choose a permitted year. 2) System checks earlier years are submitted. 3) Snapshot with earlier entries goes to the generator. 4) Draft saved as IN_PROGRESS. | Earlier year not submitted: refused (409). No solution: blocking constraints listed. Time limit exceeded: aborted. |
| UC-06 | First Year / All-Year Coordinator | As a coordinator, I validate my year and review its violations. | 1) Run validation. 2) See each violation (rule, year, division, day, period). 3) Edit a session; re-validated. | Boundary: an edit onto an occupied slot is flagged immediately. No violations: 'No conflicts'. |
| UC-07 | Admin / HOD | As the HOD, I publish the approved master timetable. | 1) Click Publish. 2) Publish gate checks violations and freshness. 3) Master becomes PUBLISHED; users notified. | Hard violation or out-of-date validation: blocked with the reason. |
| UC-08 | Faculty | As a faculty member, I view my approved timetable across four years and my workload. | 1) Log in. 2) Open My Timetable. 3) Combined grid, subjects, rooms and workload are shown. | Not yet published: 'Not published'. Boundary: workload exactly at maximum shown as at-limit. |
| UC-09 | Faculty (optional) | As a faculty member, I raise a change request on my published timetable. | 1) Choose a session. 2) Enter change and reason. 3) Submit; status Submitted. | Request that would clash: warned. Reason empty: blocked. |
| UC-10 | Admin / HOD (optional) | As the HOD, I approve or reject faculty change requests. | 1) Open request queue. 2) Review request and workload context. 3) Approve or reject; status updates. | Approval would create a clash: HOD warned. Already decided: refused. |
| UC-11 | Admin / HOD | As the HOD, I view all four years and the reports. | 1) Open reports. 2) Pick year-, division-, faculty- or room-wise view. 3) Review workload and conflict totals. | Faculty over maximum workload is highlighted. No data for the semester: empty-state message. |
| UC-12 | Admin / HOD, coordinators | As a user with access, I retrieve an earlier saved version of a timetable. | 1) Open version history. 2) Select a version. 3) System displays it. | Version does not exist: error. Only one version: list is empty. |
| UC-13 | First Year Coordinator | As the First Year Coordinator, I submit Year 1 and share it with the All-Year Coordinator. | 1) Click Submit. 2) Year 1 is validated. 3) Status becomes SUBMITTED; version saved; All-Year Coordinator notified. | Hard violation: refused with list. Wrong user type: 403. |
| UC-14 | All-Year Coordinator | As the All-Year Coordinator, I submit Year 2, 3 or 4 after completing it. | 1) Click Submit on the year. 2) Year is validated. 3) Status becomes SUBMITTED; next year enabled. | Hard violation: refused. Previous year not submitted: refused (409). |
| UC-15 | All-Year Coordinator (HOD may re-run) | As the All-Year Coordinator, I run combined validation across all four years. | 1) Start combined validation. 2) Each year and the merged timetable are checked. 3) Master becomes AWAITING_HOD_APPROVAL or VALIDATION_FAILED. | A year not submitted: refused. Cross-year clash: violation names both years. |
| UC-16 | Admin / HOD | As the HOD, I approve or reject the master timetable. | 1) Review four years and the combined report. 2) Approve (APPROVED) or reject with remarks. 3) Rejection reopens the chosen years. | Master not in AWAITING_HOD_APPROVAL, or result out of date: refused. |
| UC-17 | Admin / HOD | As the HOD, I reopen a submitted year with a reason. | 1) Choose year and enter reason. 2) Year becomes REOPENED; master NOT_READY. 3) First saved change flags later years. | Year not submitted: refused. Reason empty: blocked. |
| UC-18 | All-Year Coordinator | As the All-Year Coordinator, I revalidate years flagged REVALIDATION_REQUIRED. | 1) Open a flagged year. 2) System re-checks it against the changed earlier years. 3) Pass: back to SUBMITTED. | Fail: violations shown; coordinator edits or regenerates and resubmits. |
| UC-19 | Admin / HOD | As the HOD, I monitor each year's submission status. | 1) Open progress view. 2) See status of Years 1–4 and the master. 3) Open any year. | No year started: all NOT_STARTED shown. |
| REMINDER: Use cases should cover normal, boundary, and exception paths — not only the happy path. | REMINDER: Use cases should cover normal, boundary, and exception paths — not only the happy path. | REMINDER: Use cases should cover normal, boundary, and exception paths — not only the happy path. | REMINDER: Use cases should cover normal, boundary, and exception paths — not only the happy path. | REMINDER: Use cases should cover normal, boundary, and exception paths — not only the happy path. |

2. Use Case Diagram

Draw the complete use case diagram for the proposed system. Show all primary actors, system boundary, major use cases, and relevant <<include>> / <<extend>> relationships where applicable. The diagram must be consistent with the use cases or user stories listed above.

|  |
| --- |

CHECK: Every actor and major use case shown in the diagram must correspond to the use case / user story table.

| EVIDENCE 3 OF 7 — ACCEPTANCE CRITERIA SHEET<br>Stage S1 — Functional Requirements Engineering | General, Theme-Independent |
| --- |

1. Acceptance Criteria per Requirement

| Requirement ID | Acceptance Criteria | Test / Verification Method |
| --- | --- | --- |
| FR-01 | A valid record is saved and listed; a record with a missing required field or duplicate ID is rejected; edits and deletes appear in the list; a coordinator or faculty account trying to edit master data is refused. | Functional CRUD test; negative role test |
| FR-02 | Constraint values for a semester and year are saved and retrieved unchanged; a changed value takes effect in the next generation run with no code change. | Functional test; configuration-change test |
| FR-03 | A saved availability of 'Friday P1–P3 unavailable' appears in the snapshot sent to generation, and the generated timetable has no session for that faculty in those slots. | Functional test; inspect generated output |
| FR-04 | Year 2 generated with Year 1 submitted places no session on a faculty or room slot used by Year 1; the same holds for Year 3 against Years 1–2 and Year 4 against Years 1–3; every required period is placed once. | System test on seeded data; check against stored earlier years |
| FR-05 | The score (2 × preference matches − workload variance) is reported; with unsatisfiable preferences, preferences are relaxed before workload balance and no hard constraint is relaxed. | Unit test of scoring and relaxation order |
| FR-06 | Seeded faculty, room and section clashes inside one year are each reported with type, year, division, day, period and entities; a manual edit that creates a clash is flagged immediately. | Unit tests with known-conflict inputs; manual-edit scenario |
| FR-07 | A year with a faculty over maximum workload, a subject short of required hours, or a lab subject in a classroom reports the violation, and Submit is refused until it is fixed. | One test case per rule; submit-block test |
| FR-08 | Valid credentials open the dashboard for the user's role; stored password is a hash; a First Year Coordinator calling a Year 2 endpoint, a Faculty user calling generate, and a coordinator calling approve are each refused with 403. | Functional test; database inspection; role × subtype × endpoint matrix |
| FR-09 | A logged-in faculty member sees only their own timetable, with sessions from all four years, subjects, rooms and the workload total; nothing is shown before the master timetable is published. | Functional test with two faculty accounts |
| FR-10 | Optional: a submitted request is stored as Submitted; the HOD decision changes its status; an illegal status jump is refused. | State-transition unit tests; functional test |
| FR-11 | Year-, division-, faculty- (all years) and room-wise views list the same sessions as the stored timetable; workload totals equal each faculty's sessions across years; the progress report shows each year's status. | Cross-check of views against database counts |
| FR-12 | Submitting a year again after a reopen creates version 2; retrieving version 1 returns exactly what was submitted as version 1. | Functional test |
| FR-13 | After a submit, validation failure, approval, publication or revalidation flag, the affected users see a notification on their next refresh; unaffected users receive none. | Functional test with affected and unaffected accounts |
| FR-14 | With Year 1 not submitted, a Year 2 generate request returns 409 and generates nothing; after Year 1 is submitted it succeeds; the same holds for Years 3 and 4. | Functional test through the API, not only the screen |
| FR-15 | A year with a hard violation cannot be submitted; after a valid submit the year is SUBMITTED, editing is refused, and the All-Year Coordinator can see the shared Year 1 timetable. | Functional test; role test |
| FR-16 | The snapshot for Year 3 contains the entries of Years 1 and 2 only when both are SUBMITTED or LOCKED; draft or reopened years are not included. | Integration test of snapshot content |
| FR-17 | With F01 on Monday P2 in Year 1 and Year 2, each year passes alone and the combined check reports exactly one faculty clash naming both years; seeded room and combined-workload violations are also reported; it refuses to run until all four years are submitted. | Unit tests with cross-year inputs; workflow test |
| FR-18 | Reopening Year 1 and saving a change sets Years 2–4 to REVALIDATION_REQUIRED and the master to NOT_READY; changing Year 3 flags only Year 4; a flagged year with no clash returns to SUBMITTED after revalidation. | Status-transition tests; workflow test |
| FR-19 | The HOD can approve a passing master timetable (APPROVED); rejection requires remarks and reopens the chosen years; a coordinator or faculty user attempting either is refused. | Functional test; role test |
| FR-20 | Publishing with an open hard violation, or after any year changed since the last combined validation, throws PublishBlockedException and the master stays unpublished; publishing a valid, current, approved master succeeds. | Unit test of PublishGate; workflow test |
| NFR-01 | Generation of a pilot-size year completes in ≤ 5 minutes on a standard laptop in 3 consecutive runs. | Timed performance test |
| NFR-02 | All seeded within-year and cross-year clashes in the test suite are detected and no clean timetable is flagged. | Automated unit and regression test suite |
| NFR-03 | No protected endpoint returns data without a valid token for the correct role and subtype; the 5th consecutive failed login locks the account; no plain-text password is stored. | Negative test of every endpoint; database and code review |
| NFR-04 | From login, a faculty member reaches their timetable in ≤ 3 clicks; 3 test users complete the task without help. | Usability walkthrough with click count |
| NFR-05 | Inserting a record with a non-existent faculty, room or division ID fails; two simultaneous edits to the same slot of one year leave exactly one record. | Database integrity test; two-session concurrency test |
| NFR-06 | Login, timetable view and submit screens work in the latest Chrome, Edge and Firefox and at 360 px width. | Cross-browser manual checklist |
| NFR-07 | Each submit, reopen, validation, approval and publication creates one audit entry with user, time and reason, and entries cannot be edited through the application. | Functional test; audit table inspection |
| NFR-08 | Changing an earlier year while a generation run is in progress does not alter the snapshot that run uses; draft years never appear in a snapshot. | Concurrency test of snapshot building |
| REMINDER: Acceptance criteria must be specific and testable — vague criteria will not pass Gate 1 review. | REMINDER: Acceptance criteria must be specific and testable — vague criteria will not pass Gate 1 review. | REMINDER: Acceptance criteria must be specific and testable — vague criteria will not pass Gate 1 review. |

| EVIDENCE 4 OF 7 — REQUIREMENT PRIORITY TABLE<br>Stage S1 — Functional Requirements Engineering | General, Theme-Independent |
| --- |

1. Priority Classification

| Requirement ID | Description | Priority | Justification |
| --- | --- | --- | --- |
| FR-01 | Manage master data | Mandatory | Nothing can be generated without master data. |
| FR-02 | Configure constraints per year | Mandatory | Constraints drive generation; core to the S0 problem. |
| FR-03 | Store faculty availability and preferences | Mandatory | Availability is a stated hard input. |
| FR-04 | Sequential year-by-year generation | Mandatory | Core purpose, and the guide's mandatory process. |
| FR-05 | Soft-constraint scoring and relaxation | Challenge | A hard-constraint-valid timetable is acceptable without optimisation. |
| FR-06 | Detect clashes inside a year | Mandatory | Highest-priority need in the S0 prioritisation. |
| FR-07 | Per-year rule checks, block bad submission | Mandatory | Prevents an invalid year being handed on. |
| FR-08 | Authentication and role/subtype permissions | Mandatory | Protects data and enforces who may do what. |
| FR-09 | Faculty combined four-year view | Mandatory | Main need of the largest stakeholder group. |
| FR-10 | Faculty change requests (optional) | Challenge | Not in the finalized role description; stretch item. |
| FR-11 | Views and reports | Mandatory | HOD needs reports before approving. |
| FR-12 | Version history | Challenge | Lowest-urgency S0 need; refinement. |
| FR-13 | Notifications | Challenge | Convenience; users can check the portal instead. |
| FR-14 | Sequence control | Mandatory | The guide requires the order Year 1 → Year 4. |
| FR-15 | Submit and lock a year | Mandatory | Defines when the next stage may start. |
| FR-16 | Supply earlier-year allocations | Mandatory | Without it later years would clash with earlier ones. |
| FR-17 | Combined four-year validation | Mandatory | Individually valid years can still clash across years. |
| FR-18 | Reopen and revalidation | Mandatory | Keeps later years correct after an earlier year changes. |
| FR-19 | HOD approve or reject | Mandatory | Final control step in the guide's workflow. |
| FR-20 | Publish gate | Mandatory | Prevents publishing an invalid master timetable. |
| NFR-01 | Generation time per year | Mandatory | Unusable if generation is too slow. |
| NFR-02 | Validation reliability | Mandatory | A missed clash defeats the purpose. |
| NFR-03 | Credential and endpoint security | Mandatory | Role separation must hold in the backend. |
| NFR-04 | Usability: ≤ 3 clicks | Challenge | Helps adoption; refine after core functions. |
| NFR-05 | Data integrity and concurrency | Mandatory | Foundation for consistent data. |
| NFR-06 | Browser and phone-size support | Challenge | One desktop browser is enough for acceptance. |
| NFR-07 | Audit of status changes | Challenge | Supports review but not needed for the core flow. |
| NFR-08 | Consistent earlier-year snapshot | Mandatory | Generation must never use half-saved data. |
| REMINDER: Mandatory requirements must be satisfied for acceptance; Challenge requirements are stretch targets. | REMINDER: Mandatory requirements must be satisfied for acceptance; Challenge requirements are stretch targets. | REMINDER: Mandatory requirements must be satisfied for acceptance; Challenge requirements are stretch targets. | REMINDER: Mandatory requirements must be satisfied for acceptance; Challenge requirements are stretch targets. |

| EVIDENCE 5 OF 7 — REQUIREMENTS TRACEABILITY MATRIX (RTM)<br>Stage S1 — Functional Requirements Engineering | General, Theme-Independent |
| --- |

1. Traceability Chain

| Req ID | Source Need<br>(S0) | Owning Engine/Module | Design Ref<br>(S2–S4) | Test Ref<br>(S6) | Status |
| --- | --- | --- | --- | --- | --- |
| FR-01 | S0 4.1 #2, #6 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-01 (planned, S6) | Baselined |
| FR-02 | S0 4.1 #2 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-02 (planned, S6) | Baselined |
| FR-03 | S0 4.1 #3, #6 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-03 (planned, S6) | Baselined |
| FR-04 | S0 4.1 #2 | E2 – Timetable Generation (DAA) | Pending (S2–S4) | TC-FR-04 (planned, S6) | Baselined |
| FR-05 | S0 4.1 #2, #3 | E2 – Timetable Generation (DAA) | Pending (S2–S4) | TC-FR-05 (planned, S6) | Baselined |
| FR-06 | S0 4.1 #1 | E3 – Domain Model & Rule Validation (OOP) | Pending (S2–S4) | TC-FR-06 (planned, S6) | Baselined |
| FR-07 | S0 4.1 #1, #4  | E3 – Domain Model & Rule Validation (OOP) | Pending (S2–S4) | TC-FR-07 (planned, S6) | Baselined |
| FR-08 | S0 5.1 #5 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-08 (planned, S6) | Baselined |
| FR-09 | S0 4.1 #3 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-09 (planned, S6) | Baselined |
| FR-10 | S0 4.1 #4 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-10 (planned, S6) | Baselined |
| FR-11 | S0 4.1 #4 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-11 (planned, S6) | Baselined |
| FR-12 | S0 4.1 #5 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-12 (planned, S6) | Baselined |
| FR-13 | S0 4.1 #5 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-13 (planned, S6) | Baselined |
| FR-14 | S0 4.1 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-14 (planned, S6) | Baselined |
| FR-15 | S0 4.1 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-15 (planned, S6) | Baselined |
| FR-16 | S0 4.1 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-16 (planned, S6) | Baselined |
| FR-17 | S0 4.1 | E3 – Domain Model & Rule Validation (OOP) | Pending (S2–S4) | TC-FR-17 (planned, S6) | Baselined |
| FR-18 | S0 4.1 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-FR-18 (planned, S6) | Baselined |
| FR-19 | S0 4.1 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-FR-19 (planned, S6) | Baselined |
| FR-20 | S0 4.1 | E3 – Domain Model & Rule Validation (OOP) | Pending (S2–S4) | TC-FR-20 (planned, S6) | Baselined |
| NFR-01 | S0 4.1 #2 | E2 – Timetable Generation (DAA) | Pending (S2–S4) | TC-NFR-01 (planned, S6) | Baselined |
| NFR-02 | S0 4.1 #1 | E3 – Domain Model & Rule Validation (OOP) | Pending (S2–S4) | TC-NFR-02 (planned, S6) | Baselined |
| NFR-03 | S0 5.1 #5 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-NFR-03 (planned, S6) | Baselined |
| NFR-04 | S0 4.1 #3 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-NFR-04 (planned, S6) | Baselined |
| NFR-05 | S0 4.1 #1 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-NFR-05 (planned, S6) | Baselined |
| NFR-06 | S0 4.1 #3 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-NFR-06 (planned, S6) | Baselined |
| NFR-07 | S0 4.1 #5 | E4 – Access, Workflow & Reporting (Web Technology) | Pending (S2–S4) | TC-NFR-07 (planned, S6) | Baselined |
| NFR-08 | S0 4.1 | E1 – Data & Constraint Configuration (DBMS) | Pending (S2–S4) | TC-NFR-08 (planned, S6) | Baselined |
| REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. | REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. | REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. | REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. | REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. | REMINDER: This is a LIVE document — update it at every subsequent gate as design and test references become available. |

| ENGINE DECOMPOSITION TEMPLATE — STUDENT ENTRY<br>Stage S1 — Functional Requirements Engineering | Gate 1 Requirements Baseline |
| --- |

## 1. Requirement Clustering Sheet

| Cluster ID | Cluster / Responsibility Area | Requirement IDs | Common Technical Responsibility | Engine |
| --- | --- | --- | --- | --- |
| C1 | Data, constraint and status management | FR-01, FR-02, FR-03, FR-12, FR-16, FR-18, NFR-05, NFR-08 | Persist valid data, year/master statuses and versions, and supply earlier-year allocations | E1 |
| C2 | Schedule synthesis | FR-04, FR-05, NFR-01 | Search a constrained assignment space for one year, avoiding earlier-year occupations | E2 |
| C3 | Domain model and rule validation | FR-06, FR-07, FR-17, FR-20, NFR-02 | Model the timetable as objects and verify it within a year and across years | E3 |
| C4 | Secure access and stage workflow | FR-08, FR-14, FR-15, FR-19, NFR-03, NFR-07 | Authenticate users, enforce roles and stage order, control submission and approval | E4 |
| C5 | Role-scoped presentation of results | FR-09, FR-10, FR-11, FR-13, NFR-04, NFR-06 | Deliver published data as role-specific views, reports and notifications | E4 |
| REMINDER: Use the decomposition flow: Requirement → Cluster → Technical Responsibility → Engine → Student Owner. | REMINDER: Use the decomposition flow: Requirement → Cluster → Technical Responsibility → Engine → Student Owner. | REMINDER: Use the decomposition flow: Requirement → Cluster → Technical Responsibility → Engine → Student Owner. | REMINDER: Use the decomposition flow: Requirement → Cluster → Technical Responsibility → Engine → Student Owner. | REMINDER: Use the decomposition flow: Requirement → Cluster → Technical Responsibility → Engine → Student Owner. |

## 2. Engine Decomposition Matrix

| Engine ID | Engine Name | Requirement Cluster(s) | Primary Technical Responsibility | Inputs | Outputs | State / Data Owned | Core Mechanism / Algorithm | Dependencies / Interface | Failure Cases / Recovery | Primary KPI |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| E1 | Data & Constraint Configuration Engine | C1 (FR-01–03, 12, 16, 18; NFR-05, 08) | Persist data, statuses, versions; supply earlier years | Data entry, constraints, drafts, status events | Validated records, snapshot with earlier entries | Master data, year/master status, audit log | Normalized schema, integrity constraints, ACID | Feeds E2 via E4; stores E3 results | Bad reference: rollback; stage not ready: refuse | 100% bad inserts rejected; 0 snapshots from unsubmitted years |
| E2 | Timetable Generation Engine | C2 (FR-04, 05; NFR-01) | Generate one year avoiding earlier years | Snapshot with fixed entries | Candidate timetable, score | In-memory search state, run log | CSP, backtracking, forward checking, MRV | Reads E1 snapshot; output to E3 | Infeasible: report blockers; timeout: abort | Valid on 100% feasible runs; ≤ 5 min |
| E3 | Domain Model & Rule Validation Engine | C3 (FR-06, 07, 17, 20; NFR-02) | Model domain; verify year and combined timetable | Timetable(s), rule values | Violations, verdict, publish decision | Domain objects, rule objects, latest report | Classes, ValidationRule interface, inheritance, Strategy, JUnit | From E2 and E4; reads E1 values | Cross-year clash: violation names both years | 100% seeded clashes found; 0 false positives |
| E4 | Access, Workflow & Reporting Engine | C4, C5 (FR-08–11, 13–15, 19; NFR-03, 04, 06, 07) | Secure access, stage control, approval, reports | Credentials, requests, decisions | Dashboards, reports, notifications, 403/409 | Accounts, tokens, notifications, audit entries | REST, JWT, bcrypt, role + subtype checks | Calls E1, E2, E3 in order | Wrong role: 403; out of order: 409 | 0 open endpoints; ≤ 3 clicks |
| REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. | REMINDER: A valid engine must be independently explainable, own a distinct technical responsibility, and be verifiable through measurable evidence. |

| ENGINE 01 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team | ENGINE 01 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team |
| --- | --- |
| Engine ID | E1 | E1 |
| Engine Name | Data & Constraint Configuration Engine | Data & Constraint Configuration Engine |
| Primary Student Owner — SRN | 02FE24BCS104 | 02FE24BCS104 |
| Primary Student Owner — Name | Riya Lohar | Riya Lohar |
| Requirement Cluster(s) / Requirement IDs | C1 — FR-01, FR-02, FR-03, FR-12, FR-16, FR-18, NFR-05, NFR-08 | C1 — FR-01, FR-02, FR-03, FR-12, FR-16, FR-18, NFR-05, NFR-08 |

## A. Engine Purpose and Description

| This engine is responsible for storing and governing all master data (departments, faculty, subjects, divisions, rooms/labs), scheduling constraints, each year's timetable with its status, and the master timetable with its validation results, in a normalized relational database. It exists because the sequential Year 1 → Year 4 workflow needs one consistent source of truth about what earlier years have already used. It uses DBMS schema design, integrity constraints, transactions and status tracking. It supplies each year's generation snapshot, including all submitted earlier-year allocations, and flags later years for revalidation when an earlier year changes. |
| --- |

## B. Technical Responsibility and Boundary

| Primary Responsibility | What This Engine Owns |
| --- | --- |
| This engine is responsible for persisting and validating data, year and master statuses and versions with guaranteed integrity, and supplying earlier-year allocations to the generator. | Owns: relational schema; CRUD and validation of master data; constraints and availability; year and master timetable status and version history; supply of earlier-year allocations; revalidation flags; transactions and concurrency control; stored validation results and audit records.<br>Does NOT own: timetable generation (E2); rule checking (E3); login, roles, screens and approvals (E4). |

## C. Inputs, Outputs and State

| Inputs / Trigger | Outputs / Result | State / Data Owned |
| --- | --- | --- |
| Master data and constraints from Admin/HOD via E4; availability submissions; draft timetable entries for a year | Validated records; constraint snapshot for Year N including fixed entries of earlier submitted years; saved year versions | Master-data, constraint and availability tables; year timetables and entries |
| Submit, reopen, approve and publish requests; validation reports from E3 via E4 | Updated year and master statuses; revalidation flags on later years; earlier versions; aggregate report queries for E4 | Year and master status, validation runs and violations, audit log |

## D. Core Technical Mechanism

| Algorithm / Mechanism / Rule | Why It Is Needed | Requirement(s) Supported |
| --- | --- | --- |
| Normalized schema with keys, CHECK and UNIQUE constraints, with unique keys inside each year timetable | Each fact is stored once; invalid references and double-booking inside one year are rejected by the database, while cross-year clashes are left to E3 so an earlier-year edit can be flagged instead of blocked | FR-01, FR-02, FR-03, NFR-05 |
| Year and master status tracking with an audit log | Enforces the sequential order and records who changed what and why | FR-12, FR-18, NFR-05 |
| Snapshot query over earlier SUBMITTED/LOCKED years inside one transaction | The generator always receives complete, consistent earlier-year data | FR-16, NFR-08 |
| Transactions with isolation; revalidation flagging in the same transaction as the edit | Concurrent saves never corrupt data, and later years are flagged atomically when an earlier year changes | FR-18, NFR-05 |

## E. Dependencies, Failure Behaviour and KPI

| Interface / Dependency | Possible Failure / Boundary Case | Expected Handling / Recovery | KPI / Measurement | KPI / Measurement |
| --- | --- | --- | --- | --- |
| Supplies snapshot to E2 through E4; stores results; data API used by E4 | Insert references a non-existent faculty, room or division | Transaction rolled back, field-level error returned, nothing partly saved | 100% of invalid-reference inserts rejected | 100% of invalid-reference inserts rejected |
| Earlier-year entries for Year N | Snapshot requested while an earlier year is not SUBMITTED | Snapshot refused with a clear stage error; no partial snapshot | 0 snapshots built from non-submitted years in the test set | 0 snapshots built from non-submitted years in the test set |
| Relational DBMS (product to be confirmed by the team) | Two users save or submit the same year at once | First transaction wins; the second receives a clear retry message | 0 duplicate (resource, day, period) rows after a 2-user concurrent test | 0 duplicate (resource, day, period) rows after a 2-user concurrent test |
| REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. |

| ENGINE 02 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team | ENGINE 02 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team |
| --- | --- |
| Engine ID | E2 | E2 |
| Engine Name | Timetable Generation Engine | Timetable Generation Engine |
| Primary Student Owner — SRN | 02FE24BCS067 | 02FE24BCS067 |
| Primary Student Owner — Name | Mahesh B | Mahesh B |
| Requirement Cluster(s) / Requirement IDs | C2 — FR-04, FR-05, NFR-01 | C2 — FR-04, FR-05, NFR-01 |

## A. Engine Purpose and Description

| This engine is responsible for producing one year's weekly timetable at a time, placing every required (subject, division) period into a faculty member, room, day and period without breaking any hard constraint, while treating the slots already used by all earlier submitted years as occupied. It exists because the search space is far too large for manual scheduling (the problem is NP-hard) and because each year depends on the years before it. It models the task as a Constraint Satisfaction Problem and solves it with backtracking, forward checking and minimum-remaining-values ordering. Among valid timetables it prefers the one with the best soft-constraint score. |
| --- |

## B. Technical Responsibility and Boundary

| Primary Responsibility | What This Engine Owns |
| --- | --- |
| This engine is responsible for returning, for the requested year, a hard-constraint-valid timetable that does not clash with earlier years, with the best achievable soft-constraint score. | Owns: CSP model (variables, domains, constraints); loading earlier-year entries as fixed occupied slots; backtracking and forward-checking search; variable-ordering heuristic; scoring function (preference matches × 2 − workload variance × 1) and relaxation order (preferences before workload balance).<br>Does NOT own: storing data or deciding which years are submitted (E1, E4); checking the combined timetable (E3); screens and approvals (E4). |

## C. Inputs, Outputs and State

| Inputs / Trigger | Outputs / Result | State / Data Owned |
| --- | --- | --- |
| ConstraintSnapshot for one year: sessions to place, qualified faculty, rooms, availability, workload limits and the fixed entries of earlier years | Candidate timetable for that year (subject–division–faculty–room–day–period) | In-memory search state: domains, partial assignment, best score (discarded after the run) |
| Soft-constraint preferences and workload limits | Score; relaxed-constraint report, or the unsatisfiable constraints including which earlier-year slots block them | Run log: year, parameters, duration, score |

## D. Core Technical Mechanism

| Algorithm / Mechanism / Rule | Why It Is Needed | Requirement(s) Supported |
| --- | --- | --- |
| CSP formulation in which earlier-year entries are removed from every domain before the search starts | Guarantees the year never clashes with earlier years, instead of generating years separately and merging them | FR-04, FR-16 |
| Backtracking search with forward checking | Removes impossible values immediately, so millions of combinations are never explored and a valid assignment is found in practical time | FR-04, NFR-01 |
| Minimum-remaining-values ordering; scoring function with fixed relaxation order | Places hardest-to-fit sessions (for example labs) first, ranks valid timetables, and defines what to relax when no perfect solution exists | FR-04, FR-05 |

## E. Dependencies, Failure Behaviour and KPI

| Interface / Dependency | Possible Failure / Boundary Case | Expected Handling / Recovery | KPI / Measurement | KPI / Measurement |
| --- | --- | --- | --- | --- |
| Receives snapshot from E1 through E4; returns the timetable to E4, which passes it to E3 | No assignment satisfies all hard constraints (including earlier-year occupations) | Engine stops and returns the unsatisfiable constraints and the blocking earlier-year slots; nothing is saved | Hard-constraint-valid timetable on 100% of runs with feasible test data | Hard-constraint-valid timetable on 100% of runs with feasible test data |
| Runs on the application server with a configured time limit | Search exceeds the time limit | Run aborted with a timeout message; no partial result saved | Pilot-size year completes in ≤ 5 minutes | Pilot-size year completes in ≤ 5 minutes |
| Snapshot for Year 1 has no fixed entries | Year with no earlier years, or a subject with no qualified faculty | Year 1 runs with an empty fixed set; missing faculty reported before the search | Year 1 generates with 0 fixed entries; missing-faculty error in 100% of seeded cases | Year 1 generates with 0 fixed entries; missing-faculty error in 100% of seeded cases |
| REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. |

| ENGINE 03 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team | ENGINE 03 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team |
| --- | --- |
| Engine ID | E3 | E3 |
| Engine Name | Domain Model & Rule Validation Engine | Domain Model & Rule Validation Engine |
| Primary Student Owner — SRN | 02FE24BCS089 | 02FE24BCS089 |
| Primary Student Owner — Name | Nityashri Dhundi | Nityashri Dhundi |
| Requirement Cluster(s) / Requirement IDs | C3 — FR-06, FR-07, FR-17, FR-20, NFR-02 | C3 — FR-06, FR-07, FR-17, FR-20, NFR-02 |

## A. Engine Purpose and Description

| This engine is responsible for modelling the timetable domain (faculty, room, section, session and timetable) as a set of well-encapsulated classes and for independently checking any timetable, one year at a time and all years combined, against the hard rules through rule objects that report every violation. It exists so that no timetable is published on trust: the generator may contain defects, manual edits can introduce clashes, and two years that are valid alone can still clash with each other. It applies core object-oriented concepts: encapsulation of timetable data inside classes, an abstract ValidationRule interface, inheritance from a shared ClashRule base class, polymorphic dispatch of every rule and the Strategy design pattern, so a new rule is added as a new class without modifying existing code. Clash rules use hash-based collections to find repeated (day, period, resource) bookings in one pass. The engine itself is verified by a repeatable JUnit test suite. |
| --- |

## B. Technical Responsibility and Boundary

| Primary Responsibility | What This Engine Owns | What This Engine Does NOT Own |
| --- | --- | --- |
| This engine is responsible for modelling the timetable domain as classes and verifying each year and the combined four-year timetable against all hard rules through polymorphic rule objects, reporting each violation precisely. | Domain classes (Timetable, TimetableEntry, Faculty, Room, Section) with private fields, validated constructors and accessors; ValidationRule interface and abstract ClashRule base class; concrete rules FacultyClashRule, RoomClashRule, SectionClashRule, WorkloadRule, RequiredHoursRule and LabRoomRule; Violation class and subtypes carrying year, division, resource, day and period; ValidationEngine (per-year and combined validation); PublishGate and custom exceptions; its JUnit unit and regression tests. | Creating or repairing timetables (E2); storing data and statuses (E1); login, screens and the approval workflow (E4). |

## C. Inputs, Outputs and State

| Inputs / Trigger | Outputs / Result | State / Data Owned |
| --- | --- | --- |
| One year's timetable from E2 or an edit; merged entries of several years; rule values from E1 | Violation list (rule, severity, year, other year, division, resource, day, period); pass/fail verdict | In-memory domain objects and registered rule objects; latest validation report per year and for the combined check |
| Publish request and validation-freshness flag from E4 | Publish permitted, or PublishBlockedException with the open violations | JUnit test cases and expected results (test suite) |

## D. Core Technical Mechanism

| Algorithm / Mechanism / Rule | Why It Is Needed | Requirement(s) Supported |
| --- | --- | --- |
| Encapsulation and composition: private fields, validated constructors and getters in Timetable, TimetableEntry, Faculty, Room and Section; a Timetable has-a collection of entries | Invalid or half-built objects cannot exist and timetable data changes only through controlled methods, so every rule checks a trustworthy object | FR-06, FR-07, NFR-02 |
| Abstraction and inheritance: interface ValidationRule with validate(Timetable) returning a list of Violation; abstract ClashRule implements it once and FacultyClashRule, RoomClashRule and SectionClashRule extend it, overriding only how the resource key is read | Shared clash logic is written and tested once; the HashSet of (day, period, resource) keys finds all clashes in about n operations instead of comparing every pair (n²) | FR-06, NFR-02 |
| Polymorphism and Strategy pattern: ValidationEngine holds a List of ValidationRule and calls validate() on each without knowing the concrete class; WorkloadRule, RequiredHoursRule and LabRoomRule are further implementations | A new hard rule is added as a new class with no change to existing classes (Open/Closed principle), and each rule is tested on its own | FR-07, NFR-02 |
| Combined validation: entries of several years are merged into one Timetable and the same rule objects are run on it | Finds cross-year faculty and room clashes and total workload with no extra rule code, even when each year is valid alone | FR-17, NFR-02 |
| Exception handling: custom PublishBlockedException thrown by PublishGate while any Violation is open or the validation result is out of date; constructors throw on null or invalid values | Invalid timetables cannot be published by accident and bad input fails fast with a clear message | FR-07, FR-20 |
| JUnit tests (known-conflict, known-clean, cross-year, self-comparison cases) with regression re-runs | Proves each class and rule stays correct after every code change | FR-06, FR-17, NFR-02 |

## E. Dependencies, Failure Behaviour and KPI

| Interface / Dependency | Possible Failure / Boundary Case | Expected Handling / Recovery | KPI / Measurement |
| --- | --- | --- | --- |
| Receives a year from E2 or an edit via E4; reads rule values from E1; verdict used by the E4 submit and publish steps | A manual edit introduces a clash inside a year | The matching clash rule returns a Violation naming the clashing entities; the year cannot be submitted until resolved | 100% of seeded clashes in the test suite detected; 0 false positives on clean input |
| Entries of several years supplied by E4 | Each year valid alone but one faculty or room is used twice across years | Combined check returns a Violation naming both years, the faculty or room, day and period; PublishGate blocks publication | 100% of seeded cross-year clashes detected |
| JUnit test run on every code change | Empty timetable, a session compared with itself, or null input | Constructors reject null or invalid values; an empty timetable returns an empty violation list; no false clash | All edge-case tests pass in every regression run |
| New rule class registered with ValidationEngine | A rule throws an unexpected error while validating | Engine reports that rule as failed and keeps publication blocked; other rules still run | A new rule is added with 0 edits to existing rule classes |
| Validation result compared with current year contents | An earlier year changed after the last combined validation | PublishGate treats the result as out of date and blocks publication until revalidated | 0 publications allowed with an out-of-date result in the test set |
| REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. |

| ENGINE 04 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team | ENGINE 04 — DESCRIPTION SHEET<br>S1 Engine Definition Template | Complete only for engines used by the team |
| --- | --- |
| Engine ID | E4 | E4 |
| Engine Name | Access, Workflow & Reporting Engine | Access, Workflow & Reporting Engine |
| Primary Student Owner — SRN | 02FE24BCS081 | 02FE24BCS081 |
| Primary Student Owner — Name | Anusha Kumbar | Anusha Kumbar |
| Requirement Cluster(s) / Requirement IDs | C4, C5 — FR-08, FR-09, FR-10, FR-11, FR-13, FR-14, FR-15, FR-19, NFR-03, NFR-04, NFR-06, NFR-07 | C4, C5 — FR-08, FR-09, FR-10, FR-11, FR-13, FR-14, FR-15, FR-19, NFR-03, NFR-04, NFR-06, NFR-07 |

## A. Engine Purpose and Description

| This engine is responsible for everything users interact with: secure login, backend-enforced permissions for Admin/HOD, First Year Coordinator, All-Year Coordinator and Faculty, the sequential stage workflow (generate, submit, share, approve, publish), role-specific dashboards, views, reports and notifications. It exists because the college process depends on who may do what and in which order, and today it is carried out by hand. It uses a REST API, JWT authentication, bcrypt hashing, role and coordinator-subtype checks and an HTML/CSS/JavaScript front end. It calls E1, E2 and E3 in the right order without owning their data or logic. |
| --- |

## B. Technical Responsibility and Boundary

| Primary Responsibility | What This Engine Owns | What This Engine Does NOT Own |
| --- | --- | --- |
| This engine is responsible for delivering secure, role-based web access to the sequential workflow, approvals, views and reports. | REST endpoints; login, bcrypt hashing, JWT issue and checking; role and coordinator-subtype checks; stage-order checks before generate and submit; HOD approval and rejection; dashboards for the four user views; reports, notifications and audit logging of actions. | Database schema and storage (E1); timetable generation (E2); rule and clash logic (E3). |

## C. Inputs, Outputs and State

| Inputs / Trigger | Outputs / Result | State / Data Owned |
| --- | --- | --- |
| Login credentials; generate, edit, submit and reopen requests; HOD decisions; view and report requests | Authenticated token; role-specific dashboards; year, faculty, room and master views; reports; stage errors (409) and permission errors (403) | User accounts (hashed credentials, role, coordinator type) and session tokens |
| Status events from E1 and validation results from E3 | Notifications; audit entries | Notification and audit-log records |

## D. Core Technical Mechanism

| Algorithm / Mechanism / Rule | Why It Is Needed | Requirement(s) Supported |
| --- | --- | --- |
| JWT authentication, bcrypt hashing, and role plus coordinator-subtype checks on every REST endpoint | Only the right role or subtype can generate, submit or approve; hiding buttons alone is not enough | FR-08, NFR-03 |
| Stage-order orchestration: check status, then E1 snapshot, E2 generate, E3 validate, E1 save | Enforces Year 1 → Year 4 → combined validation → approval and blocks skipping a step | FR-14, FR-15, FR-19 |
| Role-based dashboards, report queries and notifications | Each role sees only its own screens; the faculty view merges four years into one timetable | FR-09, FR-11, FR-13, NFR-04, NFR-06 |
| Audit log of every status change; optional change-request state machine | Gives traceable history and prevents invalid status jumps | FR-10, NFR-07 |

## E. Dependencies, Failure Behaviour and KPI

| Interface / Dependency | Possible Failure / Boundary Case | Expected Handling / Recovery | KPI / Measurement | KPI / Measurement |
| --- | --- | --- | --- | --- |
| Calls E1 for data and status, E2 to generate and E3 to validate; stores its records through the E1 database | A user calls an endpoint their role or subtype may not use | Request refused with 403 and the attempt is logged | 0 protected endpoints reachable with the wrong role or subtype in the access test | 0 protected endpoints reachable with the wrong role or subtype in the access test |
| Year and master status from E1 | Generation of Year N requested before Year N−1 is submitted | Refused with 409 naming the missing step; nothing generated | 100% of out-of-order requests refused | 100% of out-of-order requests refused |
| Browser clients (Chrome, Edge, Firefox, phone browser) | 5 consecutive failed logins, or an expired token | Account temporarily locked, or user redirected to login; no data exposed | Faculty reaches own timetable in ≤ 3 clicks; core screens work in 3 browsers | Faculty reaches own timetable in ≤ 3 clicks; core screens work in 3 browsers |
| REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. | REMINDER: At Gate 1, explain the engine responsibility, ownership and measurable success criteria. Detailed architecture, API implementation, database tables and code belong to later stages. |


## Embedded source images

Image placement/captions may require reviewing the original DOCX; extracted image files are preserved here.

- `Miniproject_S1_Workbook_01.png`
