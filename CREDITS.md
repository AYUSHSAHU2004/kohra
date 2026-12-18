# Credits

## AI coding tools

| Tool | Use |
| --- | --- |
| OpenAI Codex | Created the Phase 0 project skeleton, Phase 1 timetable data/loader/validation/tests, Phase 2 simulator and CLI, Phase 3 readings/provider and synthetic checkpoints, Phase 4 delay-history generator/Monte Carlo predictor/demo/tests, Phase 5 alerts/backup selection/10-minute diagnostics/tests, and Phase 6 held-out accuracy evaluation, report and reproducibility fix. |

## Build tools and libraries

| Tool or library | Version | License | Use |
| --- | --- | --- | --- |
| Apache Maven | 3.10.3 (via Maven Wrapper) | Apache-2.0 | Java build and test runner. |
| Apache Maven Wrapper | 3.3.4 | Apache-2.0 | Provides the pinned Maven distribution through `mvnw.cmd`. The Windows script includes a small guard for PowerShell returning no symlink target for a regular Maven home directory. |
| Maven Compiler Plugin | 3.16.0 | Apache-2.0 | Compiles the Java modules for Java 21. |
| Maven Surefire Plugin | 3.7.0 | Apache-2.0 | Runs the JUnit tests. |
| JUnit Jupiter | 5.14.3 | EPL-2.0 | Core smoke, timetable, simulator, readings, predictor, alerts and evaluation tests. |

JUnit's transitive test libraries are resolved by Maven from the dependency metadata. Phases 1–6 add no third-party runtime or test libraries; timetable JSON, simulation, mock-feed quality effects, checkpoints, alerts and evaluation use JDK-only code. No AWS SDK dependencies have been added. Simulator delay, fog and feed-quality constants are documented as reasonable assumptions, not measured from real data.
