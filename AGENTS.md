# Repository Instructions

## Section 2 — STRICT DEVELOPMENT RULES
1. Inspect the workspace before creating or changing files; never overwrite working files without inspecting them.
2. Do not change the agreed stack without asking. Do not create four applications; the four engines are logical modules in ONE Spring Boot project.
3. Never skip the sequential Year 1 → Year 4 workflow. Never generate years independently and merge them.
4. No fake, random or hard-coded timetable generation. The generator must be a real CSP solver.
5. Permissions are enforced in the backend; frontend-only checks are unacceptable. Never bypass backend validation.
6. Never claim a feature works unless it is implemented AND tested. Never report tests as passed unless they ran successfully.
7. No empty placeholders or TODOs while claiming completion. No buttons without real backend actions.
8. No unnecessary dependencies. Keep code understandable for an undergraduate; use meaningful names; comment non-obvious algorithm and business rules; explain important decisions in beginner-friendly language in docs.
9. Build and test after each meaningful phase; commit to Git at stable milestones (small, meaningful commits) if Git is configured.
10. Never commit secrets. DB credentials and the JWT secret come from environment variables or an untracked `application-local.properties`; commit only `application-example.properties`. Dev seed passwords also come from local configuration, never from source files.
11. Ask before major architectural changes, deleting code, or decisions that change scope, security, data structure or the mandatory workflow. Do not ask permission for routine file creation or small coding decisions.
12. Be honest about errors, incomplete work and environment limitations.
13. Use DTOs at API boundaries (never expose JPA entities), Bean Validation on requests, a global exception handler returning a consistent `ApiError`, and `@Transactional` on workflow transitions. Keep business logic out of controllers. Do not duplicate rules across generator, controllers and frontend: each hard rule is defined once in E3.

## Section 14 — PHASES AND CHECKPOINTS
At every checkpoint STOP and report: files changed, features completed, commands run with actual results, test results, remaining issues, and questions for the owner. Do not proceed until the owner approves.
- **Phase 0 → Checkpoint 0:** analysis, architecture, ER design, traceability, assumptions, roadmap. No code.
- **Phase 1 (project foundation) → Checkpoint 1:** skeleton builds, DB decision made and connected, app runs.
- **Phase 2 (E1)**, **Phase 3 (E3)**, **Phase 4 (E2) → Checkpoint 2:** persistence and integrity tests pass; Year 1 generation working and E3-verified; individual-year validation working.
- **Phase 5 (E4 auth + workflow + combined validation + approval + publication) → Checkpoint 3:** full Year 1→4→publish flow and the authorization matrix pass via API tests.
- **Phase 6 (frontend) → Checkpoint 4:** every role's demo path works in the browser.
- **Phase 7 (system testing) → Checkpoint 5:** requirement-by-requirement test report with real results and timings.
- **Phase 8 (documentation, demo readiness) → Final checkpoint.**
