# Mini_Project_Blueprint_team13

> Converted from the supplied DOCX. Source terminology and requirement IDs are retained; this is a text conversion, not a rewrite.

Weekly Workdone Statement

| Week | Date | #BP No. | Work Done | Guide Comments & Signature |
| --- | --- | --- | --- | --- |
| 1 |  | 1.1 | Motivation and objectives |  |
| 2 |  | 1.2 | Literature survey |  |
| 3 |  | 1.2 | Solution space, modules, features of the solution, relationship between features |  |
| 4 |  | 1.3, 1.4 | Interface design, inclusive design |  |
| 5 |  |  | Preparation of Review-1 |  |
| 6 |  | 1.5 | Functional & non-functional requirements collection and specifications, use-case diagram |  |

| Week | Date | #BP No. | Work Done | Guide Comments & Signature |
| --- | --- | --- | --- | --- |
| 7 |  | 2.1 | Size & placements of page elements, navigation, wireframes & implementation |  |
| 8 |  | 2.2 | High & low level designs, system model / architecture & implementation-I |  |
| 9 |  | 2.2 | High and low level design, system model / architecture and implementation |  |
| 10 |  | 2.2 | High and low level design, system model / architecture and implementation |  |
| 11 |  |  | Documentation and preparations for review |  |
| 12 |  | 2.3 | User stories |  |
| 13 |  |  |  |   |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Blueprint Version: |
| Team No.: 13 |   |

PROJECT TITLE: Constraint-Based Faculty Timetable Scheduling System

GUIDE NAME: Prof. Vaishali Parab

| Student Name | SRN Number | P1 | P2 | P3 | P4 | Total Marks |
| --- | --- | --- | --- | --- | --- | --- |
| Riya Lohar | 02FE24BCS104 |  |  |  |  |  |
| Anusha Kumbar | 02FE24BCS081 |  |  |  |  |  |
| Nityashri Dhundi | 02FE24BCS089 |  |  |  |  |  |
| Mahesh B | 02FE24BCS067 |  |  |  |  |  |
|  |  |  |  |  |  |  |

| [Your College Name]<br>Department of Computer Science and Engineering<br>Feasibility Study Report | [Your College Name]<br>Department of Computer Science and Engineering<br>Feasibility Study Report |
| --- | --- |
| Team No.: 13 | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |

| Technical | 1) Describe your project outline.<br>A web-based system that lets the college prepare faculty timetables year by year (Year 1 → Year 4), automatically avoiding faculty and room clashes with earlier years, validating each year and the combined timetable, with HOD approval and a combined personal timetable for faculty. |
| --- | --- |
| Technical | 2) Which subjects' and their topics' knowledge are required to implement the project?<br>• DBMS: relational schema, normalization, transactions<br>• DAA: constraint satisfaction, backtracking, forward checking, MRV, NP-hardness<br>• OOP: classes, interfaces, inheritance, polymorphism, exceptions, JUnit<br>• Web Technology: REST APIs, JWT, bcrypt, role-based access, HTML/CSS/JavaScript |
| Technical | 3) How many of the above you don't know?<br>• Spring Boot with JWT security and JUnit (learning in progress)<br>• Forward checking and MRV (being studied) |
| Implement-ation | 4) Will it be possible to develop a software product that matches the project's objectives in a span of 3 months?<br>Yes. Four engines are built in parallel by four members using agreed interfaces, and delivered in increments: Year 1, then Years 2–4, then combined validation and approval. |
| Implement-ation | 5) Which platform/programming languages you will require to implement the project? Do you know them?<br>Java with Spring Boot, MySQL, HTML/CSS/JavaScript, JUnit 5, Git/GitHub.<br>Java, SQL and HTML/CSS/JavaScript known; Spring Boot, JWT and JUnit in progress. |

| [Your College Name]<br>Department of Computer Science and Engineering<br>Feasibility Study Report | [Your College Name]<br>Department of Computer Science and Engineering<br>Feasibility Study Report |
| --- | --- |
| Team No.: 13 | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |

| Market | 6) Are there any existing software solutions available for the said problem? If so are there any gap(s) in them?<br>Yes: FET (Free Timetabling Software), aSc TimeTables, Untis and college ERP timetable modules.<br>Gap: they build a timetable in one run and do not follow a year-by-year submission process with role-based approval, combined cross-year validation, and revalidation when an earlier year changes. |
| --- | --- |
| Market | 7) Can you design and implement the software system using current hardware and software technologies?<br>Yes. A standard laptop or server, an open-source database and a web browser are enough. |
| Operational | 8) What are your team strengths with respect to the skills required for the project?<br>Data structures and algorithms<br>SQL and database design<br>Java and object-oriented programming<br>Web technology (HTML, CSS, JavaScript, REST) |
| Operational | 9) Give an approximate time-line of the project implementation. Which process model do you think is best suited for your problem statement?<br>Weeks 1–6: requirements and design · Weeks 7–11: parallel engine development · Weeks 12–13: integration and testing · Weeks 14–15: documentation.<br>Process model: Incremental model (Year 1 first, then Years 2–4, then combined validation and approval). |
| Financial | 10) Are there any hardware components involved? What are the current estimated cost for the project?<br>No special hardware. Existing college computers are used and all software is open source.<br>Estimated cost: ₹0 (local or college server). |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

Problem space

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

Problem Space

Faculty timetable preparation means deciding, for every subject and division, which faculty member teaches in which room on which day and period, so that nobody is in two places at once and every rule is met. In a college the work is done in stages: the First Year Coordinator prepares Year 1, the All-Year Coordinator then prepares Years 2, 3 and 4 one after another, and the HOD approves the final master timetable.

→ Rules the timetable must follow

Hard constraints: no faculty clash and no room or lab clash, inside a year and across years; no division in two places; lab subjects in lab rooms; every subject gets its required hours; faculty stay within their maximum workload.

Soft constraints: faculty preferred slots honoured where possible and workload spread evenly.

Faculty teach in more than one year, and rooms and laboratories are shared, so a timetable that looks correct for one year can still clash with another. The task is a Constraint Satisfaction Problem and is NP-hard: the number of possible assignments, even for a small department, is far too large to check by hand.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

→ Complications associated with manual timetabling

1) Short-term complications

Clashes noticed on the first day of classes

Whole years redone when a mistake is found

Overloaded faculty discovered late

2) Long-term complications

Faculty dissatisfaction and lost teaching time

No record of earlier versions

A change in Year 1 silently breaks Years 2–4

Heavy dependence on one coordinator's memory

The impact on faculty, coordinators and students is large, so it is necessary to build a process that checks every year against the years before it, automatically and early.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

STATE OF ART

Timetable scheduling is a long-studied problem and existing approaches fall into three groups.

Manual and spreadsheet scheduling: still the most common in colleges; flexible but with no automatic clash checking.

College ERP timetable modules: record a timetable rather than generate one, so conflict checking stays manual.

Dedicated timetabling software and research: FET, aSc TimeTables and Untis use heuristic or constraint-based engines. Research treats timetabling as a Constraint Satisfaction Problem solved with backtracking, graph colouring, genetic algorithms, simulated annealing, integer linear programming, and solvers such as Google OR-Tools.

→ Gap

Most tools build one timetable in a single run. They rarely follow the college's own sequence, where each year is prepared and submitted in turn and must respect the years before it, with role-based approval and revalidation when an earlier year changes. This project fills that gap.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

INTERNAL FACTORS

1) Faculty strength and specialisation: how many faculty there are, what each can teach, and who is shared between years.

2) Subjects, divisions and hours: the curriculum fixes how many periods each division needs every week.

3) Rooms and laboratories: number, capacity and type of rooms, many of them shared between years.

4) Institutional policy: maximum workload, break timings and working days.

5) Existing process and roles: a First Year Coordinator, an All-Year Coordinator and an HOD already share the work, and the system must follow it.

6) Digital readiness: comfort with spreadsheets and email, and willingness to move to a web application.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

EXTERNAL FACTORS

1) University and regulatory norms: limits on weekly teaching hours and minimum contact hours per subject.

2) Accreditation requirements: NBA/NAAC expect documented, auditable processes and records.

3) Academic calendar: semester dates, holidays and exam schedules fix the available working days.

4) Visiting and part-time faculty: fixed outside commitments limit their available slots.

5) Technology ecosystem: hosting options and the browsers and devices used by faculty.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.1 |

Addressing these internal and external factors together gives a comprehensive solution.

Efforts should focus on following the college's real process, enforcing every rule automatically, and keeping a clear record of who submitted and approved what. Including all of these factors and involving technology helps in preventing and managing timetable clashes.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

SOLUTION SPACE

The proposed solution is a web-based Constraint-Based Faculty Timetable Scheduling System that follows the college's own sequence.

The First Year Coordinator generates, validates and submits Year 1. The All-Year Coordinator then generates Year 2 using the submitted Year 1 allocations as occupied faculty and room slots, then Year 3 using Years 1 and 2, then Year 4 using Years 1 to 3. A year cannot start before the previous one is submitted.

When all four years are submitted, the system validates each year and then the combined timetable, catching clashes between years that are individually valid. The HOD reviews the report and approves or rejects the master timetable, and publication is blocked while any hard violation exists. Faculty then view their own approved timetable combined across all four years.

If an earlier year is reopened and changed, later years are marked for revalidation instead of being silently trusted.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Solution workflow: Year 1 → Year 4 → combined validation → HOD approval → faculty view

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

→ Importance of integrating Technical Solution

The search space for a timetable is too large for manual checking, so algorithms such as backtracking with forward checking are needed to find a valid assignment in reasonable time.

A relational database keeps one authoritative record of every year, status and version, so each year is generated from complete, consistent earlier-year data.

A web application with role-based access gives every user the same current information, while rule objects check each timetable automatically and report exactly where a clash occurs.

Automatic cross-year checking is the key benefit: a clash that would be noticed only when classes start is found before publication.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Developing a shared workflow in the system, where coordinators, HOD and faculty see the same status of every year, replaces scattered emails and phone calls and creates a supportive working environment.

Harnessing the power of digital solutions, the department can effectively prevent and manage the risk of timetable clashes.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

MODULES

Modules involve are:

1) Data & Constraint Configuration module (DBMS)

2) Timetable Generation module (DAA)

3) Domain Model & Rule Validation module (OOP)

4) Access, Workflow & Reporting module (Web Technology)

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

1) Data & Constraint Configuration module (DBMS)

It is the foundation of the system. It stores faculty, subjects, divisions, rooms, constraints, each year's timetable with its status and the master timetable with its validation results in a normalized relational database.

It supplies each year's generation snapshot, including the entries of all submitted earlier years, keeps version history and an audit trail, and marks later years for revalidation when an earlier year is changed. Transactions keep concurrent edits safe.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Four engines: E4 coordinates E1 (data), E2 (generation) and E3 (validation)

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

2) Timetable Generation module (DAA)

This module generates one year at a time. The task is modelled as a Constraint Satisfaction Problem: each required period is a variable, and its possible values are faculty, room, day and period combinations.

Slots already used by earlier submitted years are removed from every domain before the search starts, so the new year cannot clash with them. The search uses backtracking, forward checking and minimum-remaining-values ordering, and prefers the timetable with the best soft-constraint score.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

3) Domain Model & Rule Validation module (OOP)

This module models the timetable as classes (Timetable, TimetableEntry, Faculty, Room, Section) and checks it through rule objects. A ValidationRule interface, an abstract ClashRule and concrete rules such as FacultyClashRule, RoomClashRule and WorkloadRule report every violation.

Each year is validated alone and then all years are merged and validated together, which finds cross-year clashes. A PublishGate throws an exception while hard violations are open. A new rule is added as a new class without changing existing code, and JUnit tests protect every rule.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

4) Access, Workflow & Reporting module (Web Technology)

This module provides secure login and role-based dashboards for Admin/HOD, the First Year Coordinator, the All-Year Coordinator and Faculty. Permissions are enforced in the backend.

It enforces the order Year 1 → Year 4, runs submission and HOD approval, and provides views, reports and notifications. It calls the other three modules in the right order without owning their data or logic.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Features Of Solution

1) Accuracy: generated and combined timetables have no hard-constraint violations, inside or across years.

2) Sequential consistency: each year is built from the submitted years before it and cannot start early.

3) Reliability: a change to an earlier year marks later years for revalidation and never goes unnoticed.

4) Security: role- and type-based permissions are enforced in the backend.

5) Scalability: the engines handle more faculty, divisions and rooms without redesign.

6) Usability: each role sees only its own simple screens, and faculty see one combined timetable.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Relationship between features

Coordinator: "If every year is checked against all earlier years, will generation become slow?"  (Accuracy and Scalability)

HOD: "If Year 1 changes after Year 3 is ready, can I still trust the master timetable?"  (Reliability and Sequential consistency)

Faculty: "I want to see only my own timetable, but nobody else's."  (Usability and Security)

Accuracy and Scalability are linked: more earlier-year entries mean more constraints, so pruning the search keeps checking fast. Reliability depends on Sequential consistency: the status of every year decides what may be trusted. Security supports Usability: because each role sees only its own data, the screens stay simple and safe.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.2 |

Each year may be valid on its own, but only the combined check shows a clash between years

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

Login screen shared by all roles; the role and coordinator type decide the screen that opens.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

Admin/HOD dashboard: status of Years 1–4 and the master timetable; approve, reject and publish unlock at the right stage.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

First Year Coordinator dashboard: generate, validate and submit Year 1; Years 2–4 are not accessible.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

All-Year Coordinator dashboard: Years 2–4 in order; combined validation is available only after all four years are submitted.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

Generate a year and review violations, including clashes with earlier years.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

Combined validation report listing cross-year violations.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

HOD approval screen with remarks and the years to reopen on rejection.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.3 |

Faculty view: one timetable combining sessions from all four years.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

Inclusive Digital Society

1) Reducing the burden of manual timetabling

The system reduces the load on the coordinators by automating a task that depends on one person's manual effort each semester, and reduces errors that affect the whole department.

2) Early detection and prevention

Fair and early visibility: clashes and overloaded faculty are found before publication.

Preventive measures: each year is checked against the years before it, so errors do not travel forward.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

Dimensions of institutional adoption (adapted from a values / regulatives / knowledge framework)

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

Technical Support

Building such a web application brings several benefits:

Implementation of a constraint-solving algorithm gives accurate, clash-free schedules.

It creates a shared coordination space for coordinators, HOD and faculty.

It stores and gives access to earlier versions of every year.

Real-time dashboards show status, workload and conflicts.

Remote access to the current timetable from any device.

It can be extended with upcoming scheduling techniques.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

Institutional Support

It creates a shared environment where everyone sees the same status instead of scattered messages.

Each faculty member's workload view helps them plan the week and flag overload early.

Notifications for submissions, approvals and revalidation help nothing to be missed.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

End Users, Product Usage

1) Faculty: view their own approved timetable, subjects, rooms and workload across all years.

2) First Year Coordinator: prepares, submits and shares Year 1.

3) All-Year Timetable Coordinator: prepares Years 2–4 in order and runs combined validation.

4) Admin / HOD: oversees master data, monitors submissions and approves, rejects and publishes the master timetable.

5) Developers / maintainers: maintain the engines, update features and ensure security and privacy.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

Privacy, Security, Data Source

Enforce limits in creating accounts and in username and password conventions.

Account lock-out after a number of failed login attempts.

A secure password-recovery process for users who forget their password.

Role-based and coordinator-type-based account access, enforced in the backend.

Faculty and timetable data are shared only with authorized users.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.4 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Requirement Engineering

→ Actors

1) Faculty

End users who need to see their own approved timetable, subjects, rooms and workload

A single combined view across all four years

A simple, user-friendly interface

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

2) Timetable Coordinators

Two types of the same role

First Year Coordinator: prepares, submits and shares Year 1

All-Year Timetable Coordinator: prepares Years 2, 3 and 4 in order, submits each, and runs combined validation

Need to know exactly which earlier allocations are already occupied

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

3) Admin / HOD

Oversees master data, constraints and all four years

Monitors coordinator submissions

Reviews the combined validation report and approves, rejects and publishes

4) Developers and Designers

Design and develop the application and maintain the engines

Update features with new versions and ensure security and privacy

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Requirements

1) Infrastructure

Data storage: relational database holding all years, statuses and versions

Data preparation: faculty, subjects, rooms and divisions entered, cleaned and checked

Generation: constraints and earlier-year entries → constraint solver → year timetable

Validation: year timetable → rule objects → violations

Deployment: submit → combined validation → HOD approval → publish

Security and privacy: client → authenticated request (JWT over HTTPS) → server

User access and interface: user → login → server → database → valid → role dashboard; invalid → error

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

2) Competitor landscape

Dedicated timetabling software: FET, aSc TimeTables, Untis

College ERP modules with a basic timetable feature

Academic and research solvers using CSP, genetic algorithms or integer programming

Custom tools built on solvers such as Google OR-Tools

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

3) Cultural requirements

Timetables were first prepared by hand on paper, then in spreadsheets, which is still the norm in most departments. The latest technology brings constraint-based web applications where the rules, earlier-year allocations and approvals are handled in one system and are available remotely.

The system must follow the college's established working culture: a First Year Coordinator, an All-Year Coordinator and the HOD, each with defined responsibilities and a fixed order of work.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Functional Requirement

1) Admin/HOD shall manage faculty, subject, division, room/lab and year records; others view only. (FR-01)

2) Admin/HOD shall configure constraints per semester and year (hours, workload across years, room type/capacity). (FR-02)

3) The system shall store faculty unavailable and preferred slots and supply them to generation. (FR-03)

4) The system shall generate one year at a time in the order Year 1 → 4, treating earlier submitted years' faculty and room slots as occupied. (FR-04)

5) The system shall score timetables and relax preferences before workload balance, never hard constraints. (FR-05)

6) The system shall detect faculty, room and section clashes inside a year. (FR-06)

7) The system shall verify hours, workload and lab-room rules and refuse to submit a year with a hard violation. (FR-07)

8) The system shall authenticate users and enforce four permission sets in the backend. (FR-08)

9) Faculty shall view their own approved timetable combined across all four years, read-only. (FR-09)

10) Faculty change requests with HOD decision are optional until confirmed. (FR-10)

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

11) The system shall provide year-, division-, faculty- and room-wise views and workload, combined-conflict and submission-progress reports. (FR-11)

12) The system shall save numbered versions of each year and the master and allow earlier versions to be retrieved. (FR-12)

13) The system shall notify affected users on submit, validation failure, approval, publication and revalidation. (FR-13)

14) Generation of Year N shall be allowed only after Year N−1 is submitted, enforced in the backend. (FR-14)

15) A coordinator shall submit a year after validation; submission locks it and shares Year 1 with the All-Year Coordinator. (FR-15)

16) The system shall supply entries of all submitted earlier years to the generator as occupied slots. (FR-16)

17) The system shall validate the combined four-year timetable and report cross-year faculty, room and workload violations. (FR-17)

18) If a submitted year is reopened and modified, later years shall be marked REVALIDATION_REQUIRED and re-checked on request. (FR-18)

19) Admin/HOD shall approve or reject the master timetable with remarks; rejection reopens chosen years. (FR-19)

20) Publication shall be blocked while any hard violation exists or the validation result is out of date. (FR-20)

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Non-functional

Non-functional requirements are quality or system attributes used to ensure the overall quality, performance and usability of a system. They fall into three groups: Product, Organization and External requirements.

Product requirement consists of:

Efficiency requirement (performance and space)

Dependability requirement

Security requirement

Usability requirement

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Performance and Space requirement

Performance: generation of one year finishes within 5 minutes for a pilot-size input (NFR-01); the system detects 100% of seeded within-year and cross-year clashes with no false alarms (NFR-02).

Space: the system is accessible from laptop, tablet or phone browsers; it stores every year and version for each semester; storage allows easy sharing with the HOD and exam cell.

Consistency: generating Year N reads one consistent snapshot of earlier years (NFR-08).

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Dependability requirement

The system shall use a well-established, validated constraint-solving approach.

The system shall run checks to ensure the generation engine performs correctly.

The system shall train coordinators on how to use the constraint configuration correctly.

The system shall protect data with encryption and access control.

Security requirement

Confidentiality: only authorized users and roles can access data (NFR-03).

Availability: timetable data is available when needed by authorized users.

Integrity: every status change is logged with user, time and reason (NFR-07).

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Usability Requirement

Usability requirements ensure the system is user-friendly and gives a positive experience to its intended users. This requirement comes under product requirements.

The system shall provide a user-friendly interface; a faculty member reaches their timetable in 3 clicks or fewer (NFR-04).

The system shall work in common browsers and on phone-size screens (NFR-06).

The system shall give clear, informative feedback, for example why a stage is blocked or which clash was found.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Organization Requirement

Organization requirement includes environmental, operational and development requirements.

Environmental: the system runs on standard institutional networks and hardware and common browsers.

Operational: easy to use, reliable, low maintenance and cost-effective (open-source software).

Development: validated with sample data, usability tested with coordinators and faculty, and security tested.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

External Requirement

External requirement includes regulatory, ethical and legislative requirements. Legislative requirement is further divided into accounting and safety/security requirements.

Regulatory: follows the institution's data-handling policy and is reviewed by the department before deployment.

Ethical: faculty are told how their availability data is used; personal data is kept confidential and shared only with authorized users.

Legislative: supports oversight and early detection of clashes and workload imbalance.

Accounting: less administrative effort and clear, transparent workload distribution.

Safety / security: accurate schedules and protection of faculty data.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Login

| Description | Authenticates the user and grants access according to role and coordinator type. |
| --- | --- |
| Actors | All users |
| Trigger | User clicks the Login button on the home page |
| Pre-condition | 1) User is not logged in. 2) User is connected to the network. |
| Post-condition | User reaches the dashboard for his/her role. |
| Main case | 1) User enters username and password. 2) System verifies the hash. 3) System opens the matching dashboard. |
| Exception path | 1) Invalid combination: error message, retry. 2) Fifth consecutive failure: account locked. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Generate year timetable

| Description | Generates a year's timetable using all earlier submitted years as occupied slots. |
| --- | --- |
| Actors | First Year Coordinator (Year 1), All-Year Coordinator (Years 2–4) |
| Trigger | Coordinator clicks Generate for a permitted year |
| Pre-condition | 1) Logged in with the right coordinator type. 2) All earlier years are SUBMITTED. |
| Post-condition | A draft timetable is saved (IN_PROGRESS) and validated. |
| Main case | 1) System checks permission and stage. 2) E1 builds the snapshot with earlier entries. 3) E2 generates. 4) E3 validates. 5) Draft and violations shown. |
| Exception path | 1) Earlier year not submitted: refused (409). 2) No solution: blocking constraints listed. 3) Time limit: run aborted. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Submit and share Year 1

| Description | Submits Year 1 and shares it with the All-Year Coordinator. |
| --- | --- |
| Actors | First Year Coordinator |
| Trigger | Coordinator clicks Submit & share |
| Pre-condition | Year 1 is IN_PROGRESS and has no hard violation. |
| Post-condition | Year 1 is SUBMITTED and locked; a version is saved; All-Year Coordinator notified. |
| Main case | 1) System validates Year 1. 2) Status becomes SUBMITTED. 3) Version saved and notification sent. |
| Exception path | 1) Hard violation: submission refused with list. 2) Wrong user type: 403. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Submit Year 2, 3 or 4

| Description | Submits a completed year so that the next stage can begin. |
| --- | --- |
| Actors | All-Year Coordinator |
| Trigger | Coordinator clicks Submit on a year |
| Pre-condition | The year has no hard violation and all earlier years are SUBMITTED. |
| Post-condition | The year is SUBMITTED; the next year is enabled. |
| Main case | 1) System validates the year. 2) Status becomes SUBMITTED. 3) Next year is unlocked. |
| Exception path | 1) Hard violation: refused. 2) Earlier year not submitted: refused (409). |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Run combined validation

| Description | Checks each year and the merged four-year timetable. |
| --- | --- |
| Actors | All-Year Coordinator (HOD may re-run) |
| Trigger | User starts combined validation |
| Pre-condition | All four years are SUBMITTED. |
| Post-condition | Master status is AWAITING_HOD_APPROVAL or VALIDATION_FAILED; the result is stored. |
| Main case | 1) Each year is validated. 2) Entries are merged. 3) Rules run on the merged timetable. 4) Report saved. |
| Exception path | 1) A year not submitted: refused. 2) Cross-year clash: violation names both years. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Approve or reject master timetable

| Description | The HOD decides on the master timetable and publishes it. |
| --- | --- |
| Actors | Admin/HOD |
| Trigger | HOD opens the combined report |
| Pre-condition | Master is AWAITING_HOD_APPROVAL and the result is current. |
| Post-condition | Approved and published, or rejected with years reopened. |
| Main case | 1) HOD reviews the report. 2) Approves. 3) Publish passes the gate. 4) Users notified. |
| Exception path | 1) Reject: remarks required and years chosen are REOPENED. 2) Gate blocks publication: reason shown. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Reopen a submitted year

| Description | Reopens a submitted year for correction. |
| --- | --- |
| Actors | Admin/HOD |
| Trigger | HOD selects a year and enters a reason |
| Pre-condition | The year is SUBMITTED. |
| Post-condition | Year is REOPENED; master is NOT_READY; the first saved change marks later years REVALIDATION_REQUIRED. |
| Main case | 1) HOD chooses year and reason. 2) System reopens it. 3) Coordinator edits. 4) System flags later years. |
| Exception path | 1) Year not submitted: refused. 2) Reason empty: blocked. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 1.5 |

Use case: Revalidate flagged years

| Description | Re-checks a flagged year against the changed earlier years. |
| --- | --- |
| Actors | All-Year Coordinator |
| Trigger | Coordinator opens a REVALIDATION_REQUIRED year |
| Pre-condition | An earlier year was modified. |
| Post-condition | Year returns to SUBMITTED, or violations are shown. |
| Main case | 1) System validates the year with earlier years. 2) If no violation, status SUBMITTED. |
| Exception path | 1) Violation found: coordinator edits or regenerates and resubmits. |

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

CONTEXT DIAGRAM

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

ACTIVITY - DIAGRAM: year generation and submission

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

SEQUENCE DIAGRAM: generate year N

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

ACTIVITY - DIAGRAM: HOD approval and publication

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

SEQUENCE DIAGRAM: combined validation and approval

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

SEQUENCE DIAGRAM: reopen and revalidate

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

CLASSES AND RELATIONSHIP

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

RELATIONSHIP OF THE CLASSES

Timetable is composed of many TimetableEntry objects.

Each TimetableEntry refers to a Faculty, a Room and a Section.

ValidationEngine holds a list of ValidationRule objects and checks a Timetable.

ValidationEngine returns Violation objects that name the year, resource, day and period.

WorkflowService (E4) is the only class that calls the E1, E2 and E3 interfaces.

ConstraintSnapshot carries the sessions to place and the earlier-year entries from E1 to E2.

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

GENERALIZATION RELATIONSHIP

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

COMPOSITION OF CLASSES

| [Your College Name]<br>Department of Computer Science and Engineering | Mini-Project Title: Constraint-Based Faculty Timetable Scheduling System |
| --- | --- |
| [Your College Name]<br>Department of Computer Science and Engineering | Team No.: 13      Blueprint Version: #BP 2.2 |

CLASS DIAGRAM

Chapter 7

Testing

Test plan and test cases. The Actual Results and Pass/Fail columns are filled in after implementation.

| Req ID | Test ID | Test case description | Test steps | Test input data | Expected result | Actual / Pass-Fail |
| --- | --- | --- | --- | --- | --- | --- |
| FR-08 | TC01 | Login with valid data | 1. Open site 2. Enter user id and password 3. Click Login | Valid First Year Coordinator account | First Year dashboard opens |  |
| FR-08 NFR-03 | TC02 | Login with invalid data; lockout | 1. Enter wrong password 5 times | Valid user id, wrong password | Error each time; account locked after the 5th |  |
| FR-08 | TC03 | Wrong coordinator type calls a protected action | 1. Log in as First Year Coordinator 2. Call Year 2 generate | Year 2 | Access refused (403) |  |
| FR-14 | TC04 | Generate Year 2 before Year 1 is submitted | 1. Log in as All-Year Coordinator 2. Generate Year 2 | Year 1 IN_PROGRESS | Refused (409); nothing generated |  |
| FR-04 FR-16 | TC05 | Generate Year 2 after Year 1 is submitted | 1. Submit Year 1 2. Generate Year 2 | Seeded data | No Year 2 session uses a faculty or room slot of Year 1 |  |
| FR-06 | TC06 | Clash inside one year | 1. Add two sessions for one faculty at the same slot 2. Validate | Seeded clash | Faculty clash violation with year, division, day, period |  |
| FR-07 FR-15 | TC07 | Submit a year with a hard violation | 1. Validate year 2. Click Submit | Year with violation | Submission refused with violation list |  |
| FR-15 | TC08 | Submit a valid Year 1 | 1. Validate 2. Submit & share | Clean Year 1 | Year 1 SUBMITTED; All-Year Coordinator notified |  |

| Req ID | Test ID | Test case description | Test steps | Test input data | Expected result | Actual / Pass-Fail |
| --- | --- | --- | --- | --- | --- | --- |
| FR-17 | TC09 | Cross-year clash (valid alone) | 1. F01 Mon P2 in Year 1 and Year 2 2. Run combined validation | Seeded data | Each year passes alone; combined check reports one faculty clash naming both years |  |
| FR-20 | TC10 | Publish with an open violation | 1. Try to publish with a hard violation | Master VALIDATION_FAILED | PublishBlockedException; master stays unpublished |  |
| FR-18 | TC11 | Reopen Year 1 and change it | 1. HOD reopens Year 1 2. Coordinator edits and saves | Years 2–4 SUBMITTED | Years 2–4 REVALIDATION_REQUIRED; master NOT_READY |  |
| FR-18 | TC12 | Revalidate a flagged year | 1. Open flagged Year 2 2. Revalidate | No clash after change | Year 2 returns to SUBMITTED |  |
| FR-19 | TC13 | HOD rejects the master timetable | 1. Enter remarks 2. Select years 3. Reject | Remarks and Year 2 | Year 2 REOPENED; master NOT_READY |  |
| FR-09 | TC14 | Faculty views combined timetable | 1. Log in as faculty 2. Open My Timetable | Faculty teaching in Years 1 and 2 | One grid shows sessions from both years; nothing before publication |  |
| NFR-01 | TC15 | Generation time | 1. Generate a pilot-size year 3 times | Pilot dataset | Completes in 5 minutes or less each time |  |

Photos of Project Execution

| (a) Photos of interview with the coordinators<br>Insert photo here<br> <br> <br> <br> <br>  | (b) Photos of observation of the current process<br>Insert photo here<br> <br> <br> <br> <br>  |
| --- | --- |
| (c) Photos of requirement collection with the guide<br>Insert photo here<br> <br> <br> <br> <br>  | (d) Photos of the team during project execution<br>Insert photo here<br> <br> <br> <br> <br>  |

Figure: Pictures with client for requirement collection.


## Embedded source images

Image placement/captions may require reviewing the original DOCX; extracted image files are preserved here.

- `Mini_Project_Blueprint_team13_01.png`
- `Mini_Project_Blueprint_team13_02.png`
- `Mini_Project_Blueprint_team13_03.png`
- `Mini_Project_Blueprint_team13_04.png`
- `Mini_Project_Blueprint_team13_05.png`
- `Mini_Project_Blueprint_team13_06.png`
- `Mini_Project_Blueprint_team13_07.png`
- `Mini_Project_Blueprint_team13_08.png`
- `Mini_Project_Blueprint_team13_09.png`
- `Mini_Project_Blueprint_team13_10.png`
- `Mini_Project_Blueprint_team13_11.png`
- `Mini_Project_Blueprint_team13_12.png`
- `Mini_Project_Blueprint_team13_13.png`
- `Mini_Project_Blueprint_team13_14.png`
- `Mini_Project_Blueprint_team13_15.png`
- `Mini_Project_Blueprint_team13_16.png`
- `Mini_Project_Blueprint_team13_17.png`
- `Mini_Project_Blueprint_team13_18.png`
- `Mini_Project_Blueprint_team13_19.png`
- `Mini_Project_Blueprint_team13_20.png`
- `Mini_Project_Blueprint_team13_21.png`
- `Mini_Project_Blueprint_team13_22.png`
- `Mini_Project_Blueprint_team13_23.png`
- `Mini_Project_Blueprint_team13_24.png`
- `Mini_Project_Blueprint_team13_25.png`
- `Mini_Project_Blueprint_team13_26.png`
- `Mini_Project_Blueprint_team13_27.png`
- `Mini_Project_Blueprint_team13_28.png`
- `Mini_Project_Blueprint_team13_29.png`
