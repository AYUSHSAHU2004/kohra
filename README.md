# Fog Mode

Fog Mode is a winter travel app that estimates whether a passenger may miss a connecting train when the first train is delayed in fog, then suggests a realistic later train. The current route is a split journey because the direct train was waitlisted: New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE).

The Phase 1 timetable contains three trains arriving at DDU and five options from DDU to PNBE. Each schedule records source links, checked-on date, origin running days, station codes, times, day numbers and cumulative distances. The route data covers the relevant segment from each train's true origin through DDU or PNBE. Trains run on the weekdays they leave their origin; overnight schedules are interpreted in India Standard Time.

Timetables are taken from public sources as of 2026-12-18 and may differ from current NTES. All delays are simulated.

The project is intended to use AWS for its backend, and the demo must show where AWS fits. On Windows, run the core tests with `.\mvnw.cmd test`; the Maven Wrapper downloads Maven and project dependencies on its first run.

Phase 2 adds a deterministic simulator in `core` for train delays, platform changes, connection outcomes and later backup trains. Phase 3 turns hidden truth into seeded passenger-visible readings with missing, late, repeated and rounded updates. The delay and feed-quality values are reasonable assumptions, not measured railway performance. After compiling with the test command, run a side-by-side example with `java -cp core\target\classes com.fogmode.core.simulator.SimulatorCli 42 0.7 0.6`; the optional third argument is the gap level. Run the 500-seed fog sweep with `java -cp core\target\classes com.fogmode.core.simulator.SimulatorCli --sweep`.

Phase 4 adds a predictor that uses only the timetable, currently reported readings, a noisy fog forecast and the simulated delay-history resource. The resource contains 88,000 simulated observations generated from training seeds 1–2000; it is not real railway history. Regenerate it with `java -cp core\target\classes com.fogmode.core.simulator.DelayHistoryGenerator`. The 30-minute missed/successful journey example is `java -cp core\target\classes com.fogmode.core.simulator.PredictorDemoCli`. Monte Carlo sampling uses a separate prediction seed for repeatable estimates; it never receives the simulator's hidden seed or real fog value.

Phase 5 adds statusful passenger alerts and backup recommendations. Approved defaults warn at 60% miss risk, go urgent at 85%, recover below 35% after a warning, space non-urgent alerts by 20 simulated minutes, and wait for a second agreeing useful reading at LOW confidence unless the connection is under 60 minutes away. Backup catch chances reuse the first train's arrival and transfer samples from each Monte Carlo future. Print five repeatable alert histories with `java -cp core\target\classes com.fogmode.core.simulator.AlertHistoryCli`.
