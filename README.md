# Faculty Timetable Scheduling System

A single Spring Boot application for constraint-based faculty timetable scheduling. The four engines are packages inside one Maven module; they are not separate applications.

## Current project state

Phase 8 documentation and demo readiness are complete; the final checkpoint is ready for owner review. The Spring-served browser app supports HOD allocation version management and publication, Year 1 and sequential Years 2–4 coordinator workflows, and faculty published timetable/workload views. Known gaps and test evidence are in [docs/SYSTEM_TEST_REPORT.md](docs/SYSTEM_TEST_REPORT.md).

## Local environment

- Java 25.0.1 (Spring Boot 3.5.16 supports Java 17–25).
- Maven Wrapper in `backend/mvnw.cmd` (Maven 3.10.1).
- MySQL Community Server 8.4 LTS. MariaDB is not supported as a silent substitute.
- Local database files, downloaded tools and credentials are excluded by `.gitignore`.

For this workspace, a portable MySQL 8.4.13 instance is provisioned under `.local-tools/`, bound to `127.0.0.1:3306`. It has separate `faculty_timetable_dev` and `faculty_timetable_test` databases, and a least-scope application account. The dev schema has a locally provisioned CSE HOD account and an opt-in synthetic pilot dataset; tests use and roll back data in the test schema. `backend/src/main/resources/application-local.properties` contains the local-only application credentials. These files are intentionally untracked and must never be committed.

## Build and test

From `backend/`:

```powershell
./mvnw.cmd clean verify
```

The test suite uses the real MySQL test database. It covers E1 versioning/concurrency, E2 CSP behavior, E3 validation, API authorization, reopen/revalidation, the complete Year 1→4→publication workflow, and 12 pilot CSP performance runs. The test schema is `faculty_timetable_test`; local development uses `faculty_timetable_dev`.

## Run

Keep the local MySQL instance running, then from `backend/`:

```powershell
./mvnw.cmd spring-boot:run
```

Open `http://127.0.0.1:8080/` for the browser workspace; `http://127.0.0.1:8080/api/health` checks service health. On this workspace the local config provisions the CSE HOD (`admin`) and synthetic pilot accounts/data. Credentials stay in the ignored `backend/src/main/resources/application-local.properties`; do not paste them into source or shared documents. See [docs/LOCAL_DEMO.md](docs/LOCAL_DEMO.md) for setup and the walkthrough. Database and JWT secrets can be supplied with `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`.

## Decisions currently reflected in design

- HOD alone manages term/year/division subject-hour allocations. Each valid HOD save creates the latest approved immutable version; there is no separate allocation-approval state. Coordinators can view only their permitted years' current allocations.
- A generation request cannot select an allocation version; E1 supplies the latest approved version. The generation run records that version ID and fingerprint and must re-check it before saving.
- Coordinators edit timetable entries only, before submission, subject to E3 validation.
- Pilot defaults are assumptions and must be configuration, not solver constants: 30 subjects total across four years, 8 rooms (3 labs, 5 classrooms), and 20 faculty teaching periods weekly per faculty member.
- Generation relaxes faculty preferences before workload balance; hard constraints are never relaxed and the full run is capped at five minutes. The daily per-subject soft rule is stretch.

See `docs/PROGRESS.md`, `docs/REQUIREMENTS_STATUS.md`, `docs/architecture/`, and `docs/api/proposed-api.md` for current implementation and coverage.
