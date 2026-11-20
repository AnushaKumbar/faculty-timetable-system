# Engine interaction

The project is one Spring Boot modular monolith. E1, E2, E3 and E4 are Java modules/packages in one application, not separate deployments.

```mermaid
flowchart LR
  UI[HTML / CSS / JavaScript] --> API[E4 REST controllers]
  API --> AUTH[E4 JWT and backend authorization]
  API --> COORD[CoordinatorTimetableService]
  API --> MASTER[MasterWorkflowService]
  API --> ALLOC[AllocationVersionService]
  COORD -->|repeatable-read latest allocations and prior years| DB[(MySQL 8.x)]
  COORD -->|immutable ConstraintSnapshot| E2[E2 backtracking CSP]
  E2 -->|GenerationResult| COORD
  COORD -->|candidate schedule| E3[E3 independent validation]
  E3 -->|ValidationReport| COORD
  COORD -->|versioned timetable and provenance| DB
  MASTER -->|combined snapshots| DB
  MASTER --> E3
  MASTER -->|approval and publication versions| DB
  ALLOC -->|immutable approved allocation versions and audit| DB
```

The normal coordinator order is authorization and stage check → consistent input snapshot → CSP generation → independent E3 validation → freshness check → transactional save and audit. Year 2 cannot start until Year 1 is submitted; Years 3 and 4 follow the same rule. The HOD-only allocation workflow is separate from coordinator timetable edits.

E2 and E3 receive DTOs/value objects, not database entities. The UI reports validation results but does not define hard constraints; the backend always validates edits, submissions and publication.

The selected database is MySQL 8.x. The local workspace and MySQL choice are documented in `../LOCAL_DEMO.md` and `../SYSTEM_TEST_REPORT.md`.
