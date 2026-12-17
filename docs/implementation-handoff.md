# RTL-UNIFIED-UI-FINALIZATION-01 — Development handoff

Status: PARTIAL IMPLEMENTATION / NOT READY FOR MERGE.
Baseline: 9a04e2f72d06e44c2febfaa9c07ce72470079441.
Initial Web implementation: 7c47db93e8cc3ada233e39aeaa06710001c9cbda.

Read AGENTS.md, docs/improvement-plan.md, docs/unified-ui.md, docs/android-ui.md and learning/README.md. User assigned vocabulary content to another contributor: do not edit learning/ or merge over their work.

## Completed in code, not tested
- Web HTML/CSS/JS: five navigation pages, six candidate palettes, local theme/mode preferences, responsive navigation, existing DOM IDs and polling retained.
- Candidate dark and semantic tokens require shared cross-platform contrast verification; not final.
- Review existing CSS grid, hidden/keep-space behavior, token hiding, device picker, empty Learning state, mobile and keyboard navigation, update and Sheets dialogs.

## Remaining development (not QA-only)
- UI-01 finalize shared tokens and WCAG contrast; Android and Windows theme persistence and switching.
- UI-02 Android lock/ready/running, learning six question types, feedback/results, settings and responsive layout.
- UI-03 Windows existing forms, mixed DPI, settings and timer.
- UI-04 complete Web accessibility and any missing approved states.
- EDU-01 TX3 persisted balance separate from daily earned minutes, idempotent submit/consume, parent priority, Android start and result flows, compatibility with older clients. Add tests. Do not modify vocabulary.
- QA-01 run baseline and regression tests locally; Python server unittest, Android Gradle build, Windows dotnet build, JS syntax and browser checks, real device checks and resource measurements. Record actual results in VERIFICATION.md.

No test/build has been run for this change. No workflow, release, OTA or merge authorized. Do not label implementation complete until all remaining development is done. Independent QA follows development.
