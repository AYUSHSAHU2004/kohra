# Fog Mode specification

## Project and current scope

Fog Mode is a winter travel app that estimates whether a student traveling home on two trains may miss the second train when the first is late in winter fog. It should warn early enough to act and name the next train the student could realistically catch.

Phases 1 through 6 are complete. The project has a small, validated timetable, deterministic simulator, patchy passenger-visible readings, predictor, alert/backup-train decisions and a held-out simulated accuracy evaluation around DDU for New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE). Phase 7, AWS base, is next and remains out of scope until requested.

## Hackathon context and decisions

- The user confirms that the hackathon has already opened. The exact opening date and time, including time zone, are still pending.
- The provisional submission planning target is Sunday, 20 December 2026 at 6:00 PM IST (Asia/Kolkata). The hackathon's exact deadline time is unknown and must be updated when confirmed.
- Judging criteria have not been published to the user yet. Add them to `PROGRESS.md` when the user supplies them.
- Backend language: plain Java 21.
- Known hackathon rules: build only after the event opens; older projects do not count; AWS use is required and must appear in the demo video; submission needs a public repository, a public or unlisted YouTube video under three minutes, and a short writeup covering the problem, the build and AWS's role; the writeup must list AI coding tools; anything not shown in the video does not count; theme is winter and the festive season.
- The user's OS and shell are Windows 11 and PowerShell. The version-output field in the user's reply was a placeholder. A local check found Java 25.0.3, Node 24.11.0 and Docker 28.5.1; Maven, AWS CLI and SAM CLI were not found. Maven Wrapper is included because Maven is missing. The project targets Java 21.

## Problem

A student travels home on two trains in winter fog. The direct train was waitlisted, so the passenger is using a split journey: New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE). The first train may run late and the passenger may miss the second. Fog Mode shows the chance of missing it, warns early enough to act and names the next train they could realistically catch.

## Phase 2 demo connection and fog targets

- Default demo connection: train 12424 Dibrugarh Rajdhani from NDLS to DDU, then train 12306 Kolkata Rajdhani from DDU to PNBE.
- The passenger reaches DDU on Saturday, 2026-12-19. Both DDU stops are day 2, so both services originate Friday, 2026-12-18. Train 12424 runs daily; train 12306 runs Friday from its origin. The selected schedule is 01:13 arrival at DDU and 01:40 departure, with 5/12/25-minute platform-change estimates.
- Simulator calibration constants remain reasonable assumptions, not measurements from railway data. For this demo trip and a 500-seed sweep, fog 0.9 targets are 60–120 minutes average DDU arrival delay, 150–240 minutes at the 90th percentile, and 35–55% missed connections.
- Recalibrate only the heavy-fog end; fog 0.0 and 0.3 should stay roughly at their previous 500-seed results recorded in `PROGRESS.md`.

## Data and truth boundaries

- Use real train numbers, stations and scheduled times.
- Delays, fog readings and other simulated conditions are simulated. The app, README, demo video and writeup must all say so.
- Timetables are taken from public sources as of 2026-12-18 and may differ from current NTES. All delays are simulated.
- The Phase 1 data contains three NDLS-to-DDU arrival options and five DDU-to-PNBE departure options. Each train stores its source links, checked-on date, origin running days, station codes, scheduled arrival/departure, stop day number and cumulative distance. Stops cover the selected route segment from the train's true origin through DDU or PNBE.
- A train's running day is the weekday it departs its true origin. For a passenger's DDU calendar date, derive each train's own origin date from the DDU stop day number before checking its running days. Train schedules use India Standard Time (+05:30).
- The passenger's platform-change estimate is 5 minutes best case, 12 minutes usual and 25 minutes worst case.
- The simulator owns the hidden truth, including real delays. The predictor sees only patchy readings.
- The predictor must never read the hidden truth, simulator seed or simulator internal constants. In AWS, IAM must enforce this access boundary.
- While a run is active, never copy the seed or real fog level into `Runs` or `Readings`.

## Modules

- `core/`: pure Java logic for timetable, simulator, readings, predictor, alert rules and accuracy test; no AWS code.
- `lambdas/`: thin AWS handlers that call `core`.
- `web/`: React, Vite and TypeScript app, run locally.
- `template.yaml`: AWS SAM template.

## Train data provider

Define a `TrainDataProvider` interface and use `MockProvider` initially. A provider returns only `Reading` records for requested trains with `reportedAt` no later than the supplied simulated time. A station reading contains train number, station code, observed time, reported time, delay minutes and sequence. A synthetic passing checkpoint uses the literal label `CHECKPOINT` instead of an invented station name and records its adjacent timetable station codes and progress through that section; checkpoints are placed about every 50 km along a section. Readings contain no truth about future events. `DataQuality` has one 0.0–1.0 gap level that controls missing station/checkpoint updates, reporting delay, repeats of earlier readings and delay rounding. At gap 0 every station and checkpoint update is immediate; from gap 0.5 upward reported delays use nearest-five-minute precision. Repeated readings retain the original `observedAt`, so freshness is calculated from observation time rather than report time. The deterministic `MockProvider` is the only readings adapter that consumes `TruthRun`; the predictor receives only the provider interface and readings. A `RailRadarProvider` may come later and is out of scope for now.

## AWS flow

React app -> API Gateway HTTP API -> API Lambda -> Simulator Lambda -> Truth table and Readings table -> DynamoDB Stream -> Predictor Lambda -> Runs table and SNS email. EventBridge Scheduler calls the Simulator every minute in live mode only.

All DynamoDB tables use on-demand billing.

### Runs table

- Partition key: `runId`.
- Sort key: one of `TRIP`, `RISK#CURRENT`, `RISK#<simTime>`, `ALERT#<id>` or `RESULT`.
- Live-mode runs also have partition key `ACTIVE` and sort key `runId`.

### Readings table

- Partition key: `runId`.
- Sort key: `<reportedAt>#<trainNumber>#<sequence>`.
- DynamoDB Stream is enabled with `NEW_IMAGE`.
- Using `runId` as the partition key keeps stream order per run.
- Each simulator step also writes one `CLOCK` item containing current simulated time and fog forecast, so the predictor runs even when no train reading arrives.

### Truth table

- Partition key: `runId`.
- Sort key: `trainNumber` or `CONFIG` (seed, real fog level, gap level).
- Only the Simulator Lambda may access this table.

## Time and randomness

- All logic uses a simulated clock passed in as a value. Never call the system clock inside `core`.
- Store times as ISO-8601 with the `+05:30` offset. Trains can run past midnight.
- Every random choice comes from a passed-in seed, so the same seed produces the same run.

## Not used

Spring, Cognito, Amplify, EC2, RDS, Step Functions, any LLM, or any paid API.

## Phase 0: Setup — Done when

- The Maven test command passes.
- `AGENTS.md`, `SPEC.md` and `PROGRESS.md` exist and contain the working rules and handoff information.
- The Maven parent has `core` and `lambdas` modules, JUnit 5, and one passing sample test in `core`.
- `.gitignore`, `CREDITS.md` and a short `README.md` exist.
- `PROGRESS.md` marks Phase 0 `DONE`.

## Phase 1: Train data — Done when

- At least three arriving and five departing train schedules load from JSON and pass station, time-order and route validation.
- Every train has at least two independent public timetable sources recorded, plus `checkedOn` and origin `runningDays`; conflicts and selected values are recorded in `PROGRESS.md`.
- The passenger's NDLS → DDU → PNBE split journey, caused by a waitlisted direct train, validates with 5/12/25-minute platform-change estimates.
- Date conversion handles overnight trains and derives each train's origin service date from the journey date at DDU and that train's DDU stop day number.
- Later DDU → PNBE trains are listed in scheduled order and trains not running on their derived origin date are skipped.
- Tests cover overnight service dates, invalid time order, unknown stations, legs that do not meet, and filtering/ordering later trains.
- `PROGRESS.md` marks Phase 1 `DONE` and records the passing full Maven test run.

## Phase 2: Simulator — Done when

- A smooth time-of-day fog curve peaks around 04:00–08:00, affects late night and morning most, and has little afternoon impact.
- Seeded section delays are right-skewed, include small random recovery and possible start lateness, and never produce early departures.
- `TruthRun` contains actual stop events for the two trip trains and every eligible later backup. Connection outcome uses actual leg-one arrival, actual platform-change time and actual leg-two departure; later leg-two service can save a connection.
- `worsenFog` returns a new run while leaving events at or before the change time unchanged.
- Trip/date validation, overnight handling, later-running-train filtering, predictor import boundary, and the simulator behavior have tests; the CLI prints a journey table.
- The 500-seed heavy-fog sweep meets the fog 0.9 target ranges above while fog 0.0 and 0.3 remain roughly unchanged. `PROGRESS.md` records the table and passing full Maven tests.

## Phase 3: Patchy readings — Done when

- `Reading` records the train, point type/location, observed time, reported time, delay and sequence; checkpoint metadata identifies adjacent real stations and section progress, and reports cannot precede observations.
- A single gap level controls missing station and checkpoint updates, late reports, repeated old reports and rounding. Gap 0 returns every station and checkpoint update; gap 0.5 and above rounds every reported delay to the nearest five minutes.
- `TrainDataProvider` returns readings only for requested trains and only when their report time is no later than the supplied simulated time. Seeded `MockProvider` uses simulator truth internally without exposing future truth in its readings.
- The freshness helper calculates age from the latest useful `observedAt`; repeated old reports do not refresh it.
- Tests cover early visibility, seed repeatability, decreasing/older feeds at higher gap, repeats, gap-0 completeness and rounding. The CLI shows truth and feed rows side by side for fog 0.7 and gap 0.6.
- `PROGRESS.md` marks Phase 3 `DONE` and records passing full Maven tests.

## Phase 5: Alerts — Done when

- `AlertPolicy` returns the next status and optional alert using the approved thresholds: warn at 40% miss risk, urgent at 85%, and send a recovery message below 25% only after a warning. Keep at least 20 simulated minutes between non-urgent alerts; urgent alerts bypass the gap. LOW-confidence alerts wait for a second useful reading that still supports the alert tier unless fewer than 60 minutes remain before the connection.
- Statuses are `ON_TRACK`, `AT_RISK`, `URGENT`, `MISSED` and `CONNECTED`. Alert IDs are stable for the same run/type/step. Final `MISSED` or `CONNECTED` email results are sent only if a warning was sent before the connecting train's departure; otherwise the final result is shown in the app only.
- Alerts state the risk, reason, backup train number/name/time, data age, and the caveats `Seat availability not checked` and `Simulated data`.
- Backup trains are checked in timetable order with the same simulated futures used for the connection. Recommend the first with at least an 80% catch chance; if none qualifies, recommend the best one as uncertain. Handle no remaining backup trains clearly.
- Tests cover alert hysteresis, cooldown, recovery, LOW-confidence confirmation, duplicate IDs, terminal-email gating and backup selection. Ten-seed histories are checked at 10-minute intervals, including advance-warning lead time for missed journeys.
- `PROGRESS.md` marks Phase 5 `DONE` and records passing full Maven tests.

## Phase 6: Accuracy test — DONE; Done when

- On the laptop, run 1,000 held-out journeys with test seeds 100001–101000 at mixed fog and data-gap levels. The predictor does not receive the test seed or hidden truth.
- Record each prediction 60 minutes before the first train's scheduled DDU arrival and compare it with the simulated outcome.
- Save calibration bins, predictor and two baseline Brier scores, alert metrics and Brier scores by data-gap band in `evaluation/results.json` and readable `evaluation/RESULTS.md`, with the exact repeat command.
- State that accuracy is on simulated data only and the history and test use the same simulator. Do not tune against the test range.
- The repeat command produces identical results twice in a row, and results are accepted when the predictor beats both baselines and every calibration group with at least 30 journeys is within 15 percentage points. The user pre-approved acceptance when both checks pass.
- `PROGRESS.md` marks Phase 6 `DONE` and records the passing full Maven test run.
