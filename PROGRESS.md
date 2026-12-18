# Progress

## Current status

- Last finished phase: Phase 0 — Setup (DONE).
- Next phase: Phase 1 — Train data.

## How to run and test

From the project root in PowerShell:

```powershell
.\mvnw.cmd test
```

The Maven Wrapper downloads Apache Maven 3.10.3 and the Maven dependencies on first use. The build targets Java 21. This machine currently has JDK 25.0.3, which can compile with `--release 21`; install Java 21 to run on the specified project runtime.

## My answers and decisions

- 2026-12-18 — Hackathon opening: user confirms it has opened; exact opening date/time and time zone are pending.
- 2026-12-18 — Submission deadline: Sunday, 20 December 2026; exact time is unknown. Use 6:00 PM IST (Asia/Kolkata) as the provisional planning target until updated.
- 2026-12-18 — Judging criteria: not available yet. The known hackathon rules are in `SPEC.md`; add judging criteria here when supplied.
- 2026-12-18 — Backend language: plain Java 21.
- 2026-12-18 — OS and shell: Windows 11, PowerShell.
- 2026-12-18 — The user's version-output field was a placeholder. Local checks found Java 25.0.3, Node 24.11.0, Docker 28.5.1; Maven, AWS CLI and SAM CLI were not found. Use Maven Wrapper.

## Phase log

| Phase | Name | Status | What was built | Key files | Test result |
| --- | --- | --- | --- | --- | --- |
| 0 | Setup | DONE | Project skeleton and handoff files | `pom.xml`, `core/`, `lambdas/`, `AGENTS.md`, `SPEC.md`, `PROGRESS.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 1 test passed, 0 failures |
| 1 | Train data | TODO | | | |
| 2 | Simulator | TODO | | | |
| 3 | Patchy readings | TODO | | | |
| 4 | Predictor | TODO | | | |
| 5 | Alerts | TODO | | | |
| 6 | Accuracy test | TODO | | | |
| 7 | AWS base | TODO | | | |
| 8 | Simulator on AWS | TODO | | | |
| 9 | Predictor on AWS | TODO | | | |
| 10 | Live mode | TODO | | | |
| 11 | React app | TODO | | | |
| 12 | Demo mode | TODO | | | |
| 13 | Final check | TODO | | | |
| 14 | Video and writeup | TODO | | | |

## Known problems

- Exact hackathon opening time and submission deadline time are pending confirmation; 6:00 PM IST on 20 December 2026 is provisional.
- Judging criteria are not available yet.
- Java 21, AWS CLI and SAM CLI are not installed in the checked environment. Maven itself is not installed; `mvnw.cmd` is included and downloads Maven and dependencies on first use. Java 25 is available locally.
- Train numbers and timetable are not selected yet. No train-data provider or app features have been built in Phase 0.
