# Engine interfaces (implemented contracts)

The engines are logical packages inside one Spring Boot application. Controllers and services pass Java DTOs and value objects across engine boundaries; JPA/database entities are not passed into E2 or E3.

## E1 to E2/E3: `ConstraintSnapshot`

`com.team13.timetable.common.dto.ConstraintSnapshot` is the frozen input for one target academic year. It contains:

- term, department, target-year and calendar dimensions;
- generation time limit and workload balance target;
- latest approved HOD allocation version ID and fingerprint;
- faculty records and weekly maxima;
- target-year subjects, divisions, rooms and required weekly hours;
- faculty-subject eligibility and preferred/unavailable slots;
- non-teaching periods; and
- earlier submitted timetable entries plus their source version IDs/fingerprints.

The coordinator service loads this snapshot in a repeatable-read transaction. A generation request cannot choose an allocation version. Before saving a feasible result, the service checks that allocation and prior-year sources remain current.

## E2 output: `GenerationResult`

`com.team13.timetable.common.dto.GenerationResult` includes outcome, proposed entries, the allocation version/fingerprint, source-year versions, score, preference matches, workload variance, relaxation tier/details, explored nodes, backtracks, elapsed time and blocking constraints. E2 is a real backtracking CSP search with MRV/degree selection and forward checking; it reads no database and creates no partial timetable on timeout.

## Shared entry: `TimetableEntryDto`

The plain DTO contains an entry ID, year, division, subject, faculty, room, and one-based day/period, with display codes and validation metadata. The solver uses ID `0` for newly generated entries; persistence assigns real IDs.

## E3 output and workflow boundary

`ValidationReport` contains rule violations, failed rule IDs and the check time. E3 is the single definition point for hard validation rules. Coordinator edits, year submission and combined publication flow call E3 rather than duplicating hard rules in the UI.

`CoordinatorTimetableService` coordinates snapshot, solver, validation and year persistence. `MasterWorkflowService` coordinates combined validation, HOD review and publication. HOD allocation writes go through `AllocationVersionService`; each valid write creates a new immutable current approved version and an audit entry in one transaction.

API boundaries use request/response DTOs, Bean Validation, and a shared `ApiError` response. Protected endpoints check role, coordinator subtype and department on the backend.

For route-level access, see `../api/proposed-api.md`. For validation evidence and known gaps, see `../SYSTEM_TEST_REPORT.md`.
