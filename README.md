# Fog Mode

Fog Mode is a winter travel app that estimates whether a passenger may miss a connecting train when the first train is delayed in fog, then suggests a realistic later train. The current route is a split journey because the direct train was waitlisted: New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE).

The Phase 1 timetable contains three trains arriving at DDU and five options from DDU to PNBE. Each schedule records source links, checked-on date, origin running days, station codes, times, day numbers and cumulative distances. The route data covers the relevant segment from each train's true origin through DDU or PNBE. Trains run on the weekdays they leave their origin; overnight schedules are interpreted in India Standard Time.

Timetables are taken from public sources as of 2026-12-18 and may differ from current NTES. All delays are simulated.

The project is intended to use AWS for its backend, and the demo must show where AWS fits. On Windows, run the core tests with `.\mvnw.cmd test`; the Maven Wrapper downloads Maven and project dependencies on its first run.
