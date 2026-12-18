# Fog Mode specification

## Project and current scope

Fog Mode is a winter travel app that estimates whether a student traveling home on two trains may miss the second train when the first is late in winter fog. It should warn early enough to act and name the next train the student could realistically catch.

This is Phase 0, Setup. It creates the project skeleton and handoff files only; no product features are being built yet.

## Hackathon context and decisions

- The user confirms that the hackathon has already opened. The exact opening date and time, including time zone, are still pending.
- The provisional submission planning target is Sunday, 20 December 2026 at 6:00 PM IST (Asia/Kolkata). The hackathon's exact deadline time is unknown and must be updated when confirmed.
- Judging criteria have not been published to the user yet. Add them to `PROGRESS.md` when the user supplies them.
- Backend language: plain Java 21.
- Known hackathon rules: build only after the event opens; older projects do not count; AWS use is required and must appear in the demo video; submission needs a public repository, a public or unlisted YouTube video under three minutes, and a short writeup covering the problem, the build and AWS's role; the writeup must list AI coding tools; anything not shown in the video does not count; theme is winter and the festive season.
- The user's OS and shell are Windows 11 and PowerShell. The version-output field in the user's reply was a placeholder. A local check found Java 25.0.3, Node 24.11.0 and Docker 28.5.1; Maven, AWS CLI and SAM CLI were not found. Maven Wrapper is included because Maven is missing. The project targets Java 21.

## Problem

A student travels home on two trains in winter fog. The first may run late and the student may miss the second. Fog Mode shows the chance of missing it, warns early enough to act and names the next train they could realistically catch.

## Data and truth boundaries

- Use real train numbers, stations and scheduled times.
- Delays, fog readings and other simulated conditions are simulated. The app, README, demo video and writeup must all say so.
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
