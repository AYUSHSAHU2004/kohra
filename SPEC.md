# Fog Mode specification

## Project and current scope

Fog Mode is a winter travel app that estimates whether a student traveling home on two trains may miss the second train when the first is late in winter fog. It should warn early enough to act and name the next train the student could realistically catch.

Phase 1, Train data, is complete. The project has a small, validated timetable around DDU for New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE). Phase 2 is next and remains out of scope until requested.

## Hackathon context and decisions

- The user confirms that the hackathon has already opened. The exact opening date and time, including time zone, are still pending.
- The provisional submission planning target is Sunday, 20 December 2026 at 6:00 PM IST (Asia/Kolkata). The hackathon's exact deadline time is unknown and must be updated when confirmed.
- Judging criteria have not been published to the user yet. Add them to `PROGRESS.md` when the user supplies them.
- Backend language: plain Java 21.
- Known hackathon rules: build only after the event opens; older projects do not count; AWS use is required and must appear in the demo video; submission needs a public repository, a public or unlisted YouTube video under three minutes, and a short writeup covering the problem, the build and AWS's role; the writeup must list AI coding tools; anything not shown in the video does not count; theme is winter and the festive season.
- The user's OS and shell are Windows 11 and PowerShell. The version-output field in the user's reply was a placeholder. A local check found Java 25.0.3, Node 24.11.0 and Docker 28.5.1; Maven, AWS CLI and SAM CLI were not found. Maven Wrapper is included because Maven is missing. The project targets Java 21.

## Problem

A student travels home on two trains in winter fog. The direct train was waitlisted, so the passenger is using a split journey: New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE). The first train may run late and the passenger may miss the second. Fog Mode shows the chance of missing it, warns early enough to act and names the next train they could realistically catch.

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

Define a `TrainDataProvider` interface and use `MockProvider` initially. A `RailRadarProvider` may come later and is out of scope for now.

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
