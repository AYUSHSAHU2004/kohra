# Credits

## AI coding tools

| Tool | Use |
| --- | --- |
| OpenAI Codex | Created the Phase 0 project skeleton and handoff files. |

## Build tools and libraries

| Tool or library | Version | License | Use |
| --- | --- | --- | --- |
| Apache Maven | 3.10.3 (via Maven Wrapper) | Apache-2.0 | Java build and test runner. |
| Apache Maven Wrapper | 3.3.4 | Apache-2.0 | Provides the pinned Maven distribution through `mvnw.cmd`. The Windows script includes a small guard for PowerShell returning no symlink target for a regular Maven home directory. |
| Maven Compiler Plugin | 3.16.0 | Apache-2.0 | Compiles the Java modules for Java 21. |
| Maven Surefire Plugin | 3.7.0 | Apache-2.0 | Runs the JUnit tests. |
| JUnit Jupiter | 5.14.3 | EPL-2.0 | Phase 0 sample test in `core`. |

JUnit's transitive test libraries are resolved by Maven from the dependency metadata. No application runtime libraries or AWS SDK dependencies have been added.
