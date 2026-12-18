# Progress

## Current status

- Last finished phase: Phase 6 — Accuracy test (DONE).
- Current phase: Phase 7 — AWS base (TODO; not started).
- Next phase: Phase 7 — AWS base. Wait for the user's request before starting.

## How to run and test

From the project root in PowerShell:

```powershell
.\mvnw.cmd test
```

The Maven Wrapper downloads Apache Maven 3.10.3 and the Maven dependencies on first use. The build targets Java 21. This machine currently has JDK 25.0.3, which can compile with `--release 21`; install Java 21 to run on the specified project runtime.

## My answers and decisions

- 2026-12-18 — Hackathon opening: user confirms it has opened; exact opening date/time and time zone are pending.
- 2026-12-18 — Submission deadline: Sunday, 20 December 2026; exact time is unknown. Use 6:00 PM IST (Asia/Kolkata) as the provisional planning target until updated.
- 2026-12-18 — Judging criteria: not available yet. The user will provide them later.
- 2026-12-18 — Backend language: plain Java 21.
- 2026-12-18 — OS and shell: Windows 11, PowerShell.
- 2026-12-18 — The user's version-output field was a placeholder. Local checks found Java 25.0.3, Node 24.11.0, Docker 28.5.1; Maven, AWS CLI and SAM CLI were not found. Use Maven Wrapper.
- 2026-12-18 — Route: New Delhi (NDLS) → Pt. Deen Dayal Upadhyaya Junction (DDU) → Patna Junction (PNBE). The passenger is taking a split journey because the direct train was waitlisted.
- 2026-12-18 — User approved the three arriving candidates and five DDU-to-PNBE candidates below, and delegated timetable selection to a two-or-more-source cross-check using the majority value. Ties prefer the source closest to official Indian Railways/NTES data. User approved all eight for Phase 1 without a separate manual NTES check.
- 2026-12-18 — Platform change: best 5 minutes, usual 12 minutes, worst 25 minutes.
- 2026-12-18 — Schedule day numbers and running days are interpreted relative to departure from each train's true origin. A DDU stop on day 2 means its train originated the prior calendar day.
- 2026-12-18 — Phase 2 default demo connection: 12424 → 12306 at DDU on 2026-12-19; both trains originate Friday, 2026-12-18, so 12306's Friday-only service runs. The requested fog 0.9 targets are 60–120 minutes average delay, 150–240 minutes at the 90th percentile and 35–55% missed connections, while fog 0.0 and 0.3 stay roughly unchanged.
- 2026-12-18 — Initial Phase 5 defaults approved: warning at 60%, urgent at 85%, recovery below 35%, at least 20 simulated minutes between non-urgent alerts, and LOW-confidence alerts wait for a second useful reading unless under 60 minutes remain before the connection.
- 2026-12-19 — User approved the final Phase 5 settings: warn at 40%, recover below 25%, urgent at 85%, 20-minute spacing, and the existing LOW-confidence rule unchanged. User approved documenting synthetic checkpoint readings and the rule that terminal CONNECTED/MISSED email alerts require a prior warning before departure. User approved Phase 5 DONE.
- 2026-12-19 — User approved updating only the Phase 6 scope, status and completion checks in `SPEC.md`. The user pre-approved accepting evaluation results if predictor Brier beats both baselines and all calibration groups with at least 30 journeys are within 15 percentage points; both conditions passed.

## Phase log

| Phase | Name | Status | What was built | Key files | Test result |
| --- | --- | --- | --- | --- | --- |
| 0 | Setup | DONE | Project skeleton and handoff files | `pom.xml`, `core/`, `lambdas/`, `AGENTS.md`, `SPEC.md`, `PROGRESS.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 1 test passed, 0 failures |
| 1 | Train data | DONE | Eight cross-checked train schedules, JDK-only JSON loader, records, date-aware trip and backup-train validation | `core/src/main/java/com/fogmode/core/`, `core/src/main/resources/timetable/`, `SPEC.md`, `README.md`, `CREDITS.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 10 tests passed, 0 failures, 0 errors |
| 2 | Simulator | DONE | Smooth time-of-day fog curve, seeded section-delay model, hidden truth for trip and backup services, connection outcome, worsening-fog replay and CLI | `core/src/main/java/com/fogmode/core/simulator/`, `core/src/test/java/com/fogmode/core/simulator/`, `README.md`, `CREDITS.md`, `SPEC.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 18 tests passed, 0 failures, 0 errors |
| 3 | Patchy readings | DONE | Reading record, gap-level quality control, seed-stable MockProvider, freshness helper and side-by-side truth/feed CLI | `core/src/main/java/com/fogmode/core/readings/`, `core/src/main/java/com/fogmode/core/simulator/MockProvider.java`, `core/src/test/java/com/fogmode/core/simulator/MockProviderTest.java`, `README.md`, `CREDITS.md`, `SPEC.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 24 tests passed, 0 failures, 0 errors |
| 4 | Predictor | DONE | Seeded noisy forecast, 88,000-row simulated delay history, grouped fallback sampling, 5,000-future predictor and 30-minute demo curves | `core/src/main/java/com/fogmode/core/predictor/`, `core/src/main/java/com/fogmode/core/simulator/DelayHistoryGenerator.java`, `core/src/main/resources/history/section-delay-history.csv`, `core/src/test/java/com/fogmode/core/predictor/` | `.\mvnw.cmd test` — BUILD SUCCESS; 34 tests passed, 0 failures, 0 errors |
| 5 | Alerts | DONE | Alert state machine at approved limits, advance-warning-only terminal emails, synthetic passing checkpoints, 10-minute 10-seed histories and threshold trade-off report | `core/src/main/java/com/fogmode/core/alerts/`, `core/src/main/java/com/fogmode/core/readings/`, `core/src/main/java/com/fogmode/core/predictor/`, `core/src/main/java/com/fogmode/core/simulator/AlertHistoryCli.java`, related tests | `.\mvnw.cmd test` — BUILD SUCCESS; 51 tests passed, 0 failures, 0 errors |
| 6 | Accuracy test | DONE | Deterministic 1,000-journey held-out evaluation, calibration/Brier/alert/gap reports and analysis of unwarned misses | `core/src/main/java/com/fogmode/core/evaluation/`, `core/src/test/java/com/fogmode/core/evaluation/`, `evaluation/results.json`, `evaluation/RESULTS.md` | `.\mvnw.cmd test` — BUILD SUCCESS; 54 tests passed, 0 failures, 0 errors |
| 7 | AWS base | TODO | | | |
| 8 | Simulator on AWS | TODO | | | |
| 9 | Predictor on AWS | TODO | | | |
| 10 | Live mode | TODO | | | |
| 11 | React app | TODO | | | |
| 12 | Demo mode | TODO | | | |
| 13 | Final check | TODO | | | |
| 14 | Video and writeup | TODO | | | |

## Phase 1 timetable confirmation

Timetables checked on 2026-12-18. Each train stores the source URLs and checked-on date in `core/src/main/resources/timetable/trains.json`. The trains are represented from their true origin through the selected DDU or PNBE stop segment, with all scheduled halts in that segment. Distances are cumulative from the true origin. The values below are the selected scheduled times; day numbers are shown as D1 or D2.

| Use | Train | Origin service days | Selected segment schedule | Independent schedule sources |
| --- | --- | --- | --- | --- |
| Arrive at DDU | 12424 Dibrugarh Rajdhani | Daily | NDLS 16:20 D1 → CNB 21:00/21:05 D1 → PRYJ 23:08/23:10 D1 → DDU 01:13/01:20 D2 | [RailTC](https://railtc.in/train/12424-time-table), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12424), [eTrain](https://etrain.info/train/Dbrt-Rajdhani-12424/schedule) |
| Arrive at DDU | 12314 Sealdah Rajdhani | Daily | NDLS 16:30 D1 → CNB 21:10/21:15 D1 → DDU 01:23/01:30 D2 | [RailTC](https://railtc.in/train/12314-running-status), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12314), [eTrain](https://etrain.info/train/Sealdah-Rajdhni-12314/schedule) |
| Arrive at DDU | 12302 Howrah Rajdhani | Sun, Mon, Tue, Wed, Thu, Sat | NDLS 16:50 D1 → CNB 21:30/21:35 D1 → PRYJ 23:41/23:43 D1 → DDU 01:33/01:40 D2 | [RailTC](https://railtc.in/train/12302-time-table), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12302), [eTrain](https://etrain.info/train/Kolkata-Rjdhni-12302/schedule) |
| Depart DDU for PNBE | 12306 Kolkata Rajdhani | Friday | NDLS 16:50 D1 → CNB 21:30/21:35 D1 → PRYJ 23:41/23:43 D1 → DDU 01:33/01:40 D2 → PNBE 04:18/04:25 D2 | [RailTC](https://app.railtc.in/train/12306-time-table), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12306), [ProKerala](https://www.prokerala.com/travel/indian-railway/trains/new-delhi-howrah-rajdhani-express-940.html) |
| Depart DDU for PNBE | 12310 Rajendra Nagar Tejas Rajdhani | Daily | NDLS 17:10 D1 → CNB 21:50/21:55 D1 → PRYJ 00:01/00:03 D2 → DDU 01:53/02:00 D2 → DNR 04:15/04:17 D2 → PNBE 04:38/04:45 D2 | [RailTC](https://railtc.in/train/12310-time-table), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12310) |
| Depart DDU for PNBE | 12394 Sampoorna Kranti Express | Daily | NDLS 17:30 D1 → CNB 22:22/22:30 D1 → MZP 01:43/01:45 D2 → DDU 03:18/03:25 D2 → ARA 05:13/05:15 D2 → DNR 05:48/05:50 D2 → PNBE 06:38/06:45 D2 | [RailTC](https://app.railtc.in/train/12394-time-table), [eRail](https://erail.in/train-enquiry/12394), [IndiaRailInfo](https://indiarailinfo.com/train/pdf/sampoorna-kranti-express-12394/1448/1078/12591#page=1) |
| Depart DDU for PNBE | 12392 Shramjeevi SF Express | Daily | NDLS 13:10 D1 → GZB 13:51/13:53 D1 → MB 15:52/15:57 D1 → BE 17:16/17:18 D1 → SPN 18:23/18:25 D1 → LKO 21:20/21:30 D1 → MBLP 22:46/22:48 D1 → MFKA 23:04/23:05 D1 → SLN 23:33/23:35 D1 → JOP 00:36/00:38 D2 → BSB 02:10/02:20 D2 → DDU 03:30/03:35 D2 → DLN 04:18/04:20 D2 → GMR 04:31/04:33 D2 → BXR 04:52/04:54 D2 → DURE 05:11/05:13 D2 → BEA 05:32/05:34 D2 → ARA 06:00/06:05 D2 → BTA 06:21/06:23 D2 → DNR 06:48/06:50 D2 → PWS 06:57/06:59 D2 → PNBE 07:18/07:25 D2 | [RailTC](https://app.railtc.in/train/12392-time-table), [ProKerala](https://www.prokerala.com/travel/indian-railway/trains/shramjeevi-super-fast-express-1512.html), [IndiaRailInfo](https://d.indiarailinfo.com/train/pdf/shramjeevi-sf-express-12392/1563/334/12591#page=1) |
| Depart DDU for PNBE | 12304 Poorva Express | Wed, Thu, Sat, Sun | SSB 16:35 D1 → NDLS 17:15/17:40 D1 → ALJN 19:13/19:15 D1 → TDL 20:13/20:15 D1 → ETW 21:08/21:10 D1 → CNB 22:55/23:05 D1 → PRYJ 01:15/01:20 D2 → DDU 03:38/03:45 D2 → BXR 05:03/05:05 D2 → ARA 05:45/05:50 D2 → DNR 06:22/06:24 D2 → PNBE 06:48/06:55 D2 | [RailTC](https://app.railtc.in/train/12304-time-table), [ConfirmTkt](https://www.confirmtkt.com/train-schedule/12304), [eRail](https://erail.in/train-enquiry/12304/DDU/HWH) |

RailTC marks several displayed timetable pages `IRCTC_DIRECT`, making it the closest official-data signal available in this comparison. RailTC also states that it is independent and not affiliated with Indian Railways or IRCTC. It is not NTES. Values were selected by the user's majority-and-proximity rule; the conflicts below record the disagreements found while checking these schedules.

### Source conflicts and selected values

| Train | Conflict found | Selected value and reason |
| --- | --- | --- |
| 12424 | eTrain distances are CNB 439 km, PRYJ 633 km and DDU 774 km; RailTC and ConfirmTkt show 441, 636 and 788 km. [RailEnquiry's DDU arrivals feed](https://railenquiry.in/arrival-departure/DDU) shows 01:23/01:33, while train-specific schedules show 01:13/01:20. | Keep RailTC/ConfirmTkt distances 441/636/788 km by two-source agreement. Keep scheduled DDU 01:13/01:20, matching RailTC, ConfirmTkt and eTrain; the station feed does not identify that value as the scheduled timetable. |
| 12314 | [RailEnquiry's DDU arrivals listing](https://railenquiry.in/arrival-departure/DDU) shows 01:35/01:45, while train-specific RailTC, ConfirmTkt and eTrain show 01:23/01:30. [Its schedule page](https://railenquiry.in/mobile/schedule?train=12314) omits Thursday from its running-day list and shows CNB/DDU distances 441/788 km vs 440/787 in the three agreeing train-specific schedules. | Use DDU 01:23/01:30, daily running days and distances 440/787 km, supported by RailTC, ConfirmTkt and eTrain. |
| 12302 | eTrain shows DDU 01:35/01:45; RailTC and ConfirmTkt show 01:33/01:40. | Use DDU 01:33/01:40, the majority value and the RailTC schedule marked `IRCTC_DIRECT`. |
| 12306 | [IndiaRailInfo's older route PDF](https://d.indiarailinfo.com/train/pdf/new-delhi-howrah-rajdhani-express-via-patna-12306/1319/12591/332#page=1) gives distances 1 km below RailTC/ConfirmTkt at CNB/PRYJ/DDU/PNBE: 440/635/787/999 vs 441/636/788/1000. [TotalTrainInfo's DDU-PNBE summary](https://www.totaltraininfo.com/source/ddu/dest/pnbe) lists DDU 01:45 and PNBE 04:20 and shows all seven day flags, while train-specific schedules say Friday only. | Use RailTC/ConfirmTkt distances and current shared times DDU 01:33/01:40, PNBE 04:18/04:25. Use Friday origin running day from train-specific RailTC, ConfirmTkt and ProKerala schedules. |
| 12310 | [TotalTrainInfo's schedule](https://www.totaltraininfo.com/train/12310/schedule) (last updated 23-Feb-2025) omits the DNR stop and has CNB 21:52/21:57, DDU 01:55/02:05 and PNBE 04:40/04:50; its [DDU-PNBE summary](https://www.totaltraininfo.com/source/ddu/dest/pnbe) and [ConfirmTkt station-arrival page](https://www.confirmtkt.com/railway-stations/ddu) also list DDU 02:05. RailTC and ConfirmTkt train schedules show CNB 21:50/21:55, DDU 01:53/02:00, DNR 04:15/04:17 and PNBE 04:38/04:45. TotalTrainInfo's distances (CNB 440.2, PRYJ 634.7, DDU 787.3, PNBE 998.8 km) and [IndiaRailInfo's route PDF](https://indiarailinfo.com/train/pdf/new-delhi-rajendra-nagar-terminal-tejas-rajdhani-express-12310/1321/452/12591#page=1) (DDU/DNR/PNBE 787/989/999 km) are below the selected 441/636/788/1000 and 788/990/1000 km. | Use DDU 01:53/02:00, DNR 04:15/04:17, PNBE 04:38/04:45 and distances 788/990/1000 km from the matching current train-specific schedules. |
| 12394 | [TotalTrainInfo's schedule](https://www.totaltraininfo.com/train/12394/schedule), last updated 02-May-2024, shows DDU 03:18/03:28, ARA 05:21/05:23 and PNBE 06:35/06:45; its [station-pair table](https://www.totaltraininfo.com/source/ddu/dest/pnbe) summarizes DDU 03:28 and PNBE 06:35 and omits the DNR stop. Current RailTC/eRail show DDU 03:18/03:25, ARA 05:13/05:15, DNR 05:48/05:50 and PNBE 06:38/06:45. TotalTrainInfo distances are CNB 440.2, MZP 724.2, DDU 787.3, ARA 949.7 and PNBE 998.7 km; [IndiaRailInfo](https://indiarailinfo.com/train/pdf/sampoorna-kranti-express-12394/1448/1078/12591#page=1) lists DDU/ARA/DNR/PNBE 787/950/989/999 km vs current 788/951/990/1000 km. | Use the current matching RailTC/eRail times, include DNR, and use their distances. RailTC marks its current timetable `IRCTC_DIRECT`. |
| 12392 | [TotalTrainInfo's schedule](https://www.totaltraininfo.com/train/12392/schedule), last updated 02-May-2024, differs at MB 16:02/16:10 vs 15:52/15:57; BE 17:38/17:40 vs 17:16/17:18; SPN 18:45/18:47 vs 18:23/18:25; BSB 02:35/02:45 vs 02:10/02:20; DDU 03:33/03:43 vs 03:30/03:35; DLN 04:25/04:27 vs 04:18/04:20; GMR 04:36/04:38 vs 04:31/04:33; BXR 05:07/05:09 vs 04:52/04:54; DURE 05:21/05:23 vs 05:11/05:13; BEA 05:42/05:44 vs 05:32/05:34; ARA 06:03/06:08 vs 06:00/06:05; DNR 06:40/06:42 vs 06:48/06:50; PWS 06:47/06:49 vs 06:57/06:59; PNBE 07:05/07:15 vs 07:18/07:25. It uses old code NHH for the 22:46/22:48 stop that current schedules identify as MBLP. Current RailTC, ProKerala and IndiaRailInfo agree on the selected schedule. IndiaRailInfo distances are 1 km below RailTC at GZB/MB/BE/SPN/LKO/MBLP/MFKA/SLN/JOP/BSB, DLN/GMR/BXR/DURE/BEA/ARA/BTA/PWS/PNBE and 2 km at DNR; DDU distances match. RailTC distances for those stops are 26/167/258/328/493/582/601/632/718/776/850/866/887/903/934/955/977/998/1004/995 km vs IndiaRailInfo 25/166/256/327/491/580/599/630/716/774/849/865/886/902/933/954/976/997/1003/993. | Use the current matching DDU 03:30/03:35 through PNBE 07:18/07:25 timetable from three current sources. Use current RailTC distances, marked `IRCTC_DIRECT`. |
| 12304 | [TotalTrainInfo's 2024 schedule](https://www.totaltraininfo.com/train/12304/schedule) starts at NDLS 17:40 rather than the true origin SSB 16:35 and reports DDU 03:45/03:55, BXR 04:56/04:58, DNR 06:23/06:25 and PNBE 06:50/07:00. Its [DDU-PNBE table](https://www.totaltraininfo.com/source/ddu/dest/pnbe) gives all seven day flags even though current train-specific schedules say Wed/Thu/Sat/Sun only. Current RailTC/ConfirmTkt show SSB 16:35, NDLS 17:15/17:40, DDU 03:38/03:45, BXR 05:03/05:05, DNR 06:22/06:24 and PNBE 06:48/06:55. [IndiaRailInfo's route excerpt](https://indiarailinfo.com/train/pdf/poorva-express-via-patna-12304/1254/664/12591#page=1) starts at NDLS and measures from there, giving DDU/PNBE distances 787/999 km rather than the true SSB-origin 800/1012 km. | Use current RailTC/ConfirmTkt times, running days and true SSB origin. Day-2 DDU means a service reaching DDU on Saturday originated Friday, when this train does not run. |

The full route rows for the eight train records are available in `core/src/main/resources/timetable/trains.json`; each record has at least two independent source links and `checkedOn: 2026-12-18`.

## Phase 1 completion evidence

- Three selected NDLS-to-DDU trains and five DDU-to-PNBE trains load through `TimetableLoader`; `TimetableTest.loadsThreeArrivalsAndFiveDeparturesWithSources` confirms the counts, source fields, checked-on dates and the 5/12/25-minute trip.
- `Timetable` validates known station codes, route order, day numbers and increasing scheduled times. The invalid-time and unknown-station tests assert readable errors.
- `Timetable.originDateForJunction` derives the date independently for each train from its DDU day number. Tests cover both day-1 and day-2 junction stops, including the previous-day Friday origin for a Saturday DDU stop.
- `TimetableValidator.validateTrip` verifies that the two routes meet at DDU, that the second departure follows the first arrival, and that each train runs on its own derived origin date. Tests cover a route mismatch, too-early connection and non-running service date.
- `Timetable.laterTrainsFrom` returns later DDU-to-PNBE departures in time order and excludes the Friday-origin Poorva when the passenger reaches DDU on Saturday; verified by `TimetableTest.listsLaterTrainsInTimeOrderAndSkipsWrongOriginDay`.
- Test evidence: `.\mvnw.cmd test` — `BUILD SUCCESS`; 10 tests passed, 0 failures, 0 errors across `core` and the full Maven reactor.
- The timetable has been approved in chat: the user approved all eight selected trains and directed the source-majority selection method. Source links, checked-on dates and every recorded schedule conflict are in the JSON resources and this file.
- No third-party libraries were added in Phase 1. `CREDITS.md` records Codex use and the existing test/build tools and licences.

## Phase 2 sweep and completion evidence

The repeatable demo journey is 12424 Dibrugarh Rajdhani (NDLS → DDU) connecting to 12306 Kolkata Rajdhani (DDU → PNBE) on Saturday, 2026-12-19. Their selected DDU schedule is 01:13 arrival and 01:40 departure. The run includes both trip trains and the three later running backup services 12310, 12394 and 12392. 12304 is excluded because its true-origin service date is Friday, when it does not run. The platform transfer is sampled from a triangular 5/12/25-minute distribution. Sweep seeds are 0–499; the 90th percentile uses the nearest-rank method.

| Fog level | Average DDU arrival delay | 90th percentile delay | Missed connections |
| ---: | ---: | ---: | ---: |
| 0.0 | 1.02 min | 3.20 min | 1.4% |
| 0.3 | 4.59 min | 14.05 min | 9.6% |
| 0.6 | 12.77 min | 38.13 min | 21.4% |
| 0.9 | 89.17 min | 234.89 min | 37.2% |

These are simulator outputs from reasonable assumptions, not measured train-delay data. The prior heavy-fog output was 28.36 minutes average delay, 77.49 minutes at the 90th percentile and 30.0% missed connections. This follow-up leaves fog 0.0, 0.3 and 0.6 unchanged and adds a smooth quadratic multiplier above fog 0.6, reaching 3x section-generated delays at fog 0.9. The new fog 0.9 output meets all three requested ranges. Every simulation constant and its assumption is documented in package-private `SimulatorConfig`.

- `Simulator` validates each trip against the loaded timetable, converts each service's DDU day number to its own origin date, and filters later backups through the timetable's origin-running-day check.
- `TruthRun` stores scheduled and actual stop events for the trip trains and each eligible later backup. Connection outcome uses actual first arrival, sampled platform-change time and actual second departure, so lateness of the second train can save the connection.
- `worsenFog` produces a new run; the test verifies all actual events at or before the change time are unchanged and later truth can change.
- `SimulatorConfig` is package-private. A source-scanning test watches the predictor package and fails if it imports `SimulatorConfig` or `TruthRun`; no predictor source exists yet.
- `SimulatorTest.defaultDemoTripValidatesWhenBothOriginServicesRun` verifies the default Saturday DDU date maps both trains to Friday origins and the complete demo trip validates.
- The CLI prints a stop-by-stop sample: `java -cp core\target\classes com.fogmode.core.simulator.SimulatorCli 42 0.6`. Run the recorded sweep with `java -cp core\target\classes com.fogmode.core.simulator.SimulatorCli --sweep`.
- Final full test evidence: `.\mvnw.cmd test` — `BUILD SUCCESS`; 18 tests passed, 0 failures, 0 errors across `core` and the full Maven reactor. Tests cover the prior Phase 1 timetable cases plus deterministic truth, overnight simulation dates, demo-trip service-day validation, fog curve, 500-seed increasing delay, strictly increasing actual events, no early departures, fog-change history and the predictor boundary.

## Phase 3 patchy readings and completion evidence

- `Reading` contains only train number, station code, observed time, reported time, reported delay and sequence. Its constructor rejects reports before observation and invalid delays/sequences.
- `DataQuality` exposes one bounded gap level. `MockProvider` uses the truth run's seed to make missing, late, repeated-old and rounded updates repeatable; feed queries exclude any report after the requested simulated time.
- Repeated reports keep the old `observedAt` and delay but receive a new sequence and later `reportedAt`. `ReadingAge` selects the newest visible `observedAt`, so an old repeat cannot refresh age.
- At gap 0, the provider returns every station update immediately. Tests compare low and high gap levels over 100 seeds and verify higher gaps yield fewer readings and greater average age; gap 0.5 and above round all reported delays to five-minute increments.
- The requested CLI sample is `java -cp core\target\classes com.fogmode.core.simulator.SimulatorCli 42 0.7 0.6`. It produced 44 truth station events, 35 visible readings, 18 missing current updates, 35 late reports and 9 repeated old reports. The side-by-side output labels missing, late and repeated rows explicitly.
- `MockProviderTest.seed42Fog07Gap06FeedRoundsEveryReportedDelayToNearestFiveMinutes` confirms the same seed 42 / fog 0.7 / gap 0.6 feed reports every delay in five-minute increments.
- Final full test evidence: `.\mvnw.cmd test` — `BUILD SUCCESS`; 24 tests passed, 0 failures, 0 errors across `core` and the full Maven reactor. Phase 3 tests cover seeded repeatability, no early visibility, reported-after-observed ordering, lower/older feeds at higher gap, repeat-safe age, gap-0 completeness and five-minute rounding.
- No third-party dependencies were added; `CREDITS.md` records the existing tools and licences.

## Phase 4 predictor and review evidence

- The history generator runs the simulator exactly on training seeds 1–2000, cycling through fog levels 0.0–0.9 and grouping section delay changes and origin start delays by scheduled time band, noisy forecast band and section length band. It emits 88,000 simulated observations to `core/src/main/resources/history/section-delay-history.csv`; simulator seeds are not stored in that file, and no seed 100001 or higher is used for history.
- The forecast helper adds seeded Gaussian error to the real fog level and clips the forecast to 0.0–1.0. The predictor receives only that forecast number, the timetable/trip, readings visible by `now`, the history and an independent Monte Carlo sampling seed. It does not import `TruthRun` or `SimulatorConfig` and cannot read the simulator seed or real fog level.
- Each 5,000-future sample starts from the latest useful reading or an origin delay drawn from history, samples the remaining section changes for both trains and samples platform change between the confirmed 5/12/25-minute bounds. Empirical section changes include recovery; cumulative delay is clamped so a train is not predicted to depart early. Group fallback expands from time+forecast+length, to time+forecast, to time, then to all samples of that event type when a group has fewer than 30 records.
- A target junction reading becomes a known event after its reported time has passed; because this simulator keeps the same delay through a stop, the DDU arrival reading also identifies the planned DDU departure after that departure time. If both events are known, the predictor returns 0% or 100% using the usual 12-minute transfer estimate. Otherwise it reports Monte Carlo risk, leg-one P10/P50/P90 arrival, mean leg-two departure, the freshest observed-time age, confidence and a plain-language reason.
- The separate prediction sampling seed is used only to make Monte Carlo sampling repeatable for identical inputs. It is not the simulator seed and is never copied from simulator truth.
- Example command: `java -cp core\target\classes com.fogmode.core.simulator.PredictorDemoCli`. It selects one missed and one successful simulated run at fog 0.7 with a 0.2 gap feed, then queries every 30 simulated minutes from 21:00 to 04:00 IST. In the missed example (seed 3005), risk moves from 36.9% at 21:00 to 35.6% at 02:30, then to a definite 100% when the first DDU reading arrives at 03:00. In the successful example (seed 3000), risk starts at 34.6%, falls to 9.3% at 01:30 and becomes 0% when the second DDU reading arrives at 02:30. Full minute-by-minute curves are printed by the command and shown in chat for review.
- Predictor tests cover increasing first-train delay risk, longer scheduled connection, a late second train, wider arrival ranges with more unknown sections, same-seed determinism, definite outcomes from two reported events, bounded/noisy forecast, sparse-group fallback, history contents and the 5,000-future timing assertion. The Phase 2 source scan still passes. The recorded warmed 5,000-future test took 115 ms in this environment; the test enforces the 1-second limit.
- Full test result: `.\mvnw.cmd test` — `BUILD SUCCESS`; 34 tests passed, 0 failures, 0 errors across the full Maven reactor. No third-party dependency was added.
- Review result: both examples are sensible. The missed journey's risk becomes a definite 100% after its late DDU arrival is reported; the successful journey's risk falls to 0% after the second train's DDU update confirms enough margin. Before those updates, the estimates retain uncertainty, which matches the patchy feed.
- Phase 4 is `DONE`: all requested checks pass and both displayed examples agree with their simulated outcomes. `SPEC.md` was not changed for Phase 4 because the prior authorization limited specification edits to Phase 3 documentation.

## Phase 5 alerts and backup train — DONE

- The user approved the final alert limits on 2026-12-19: warning at 40%, urgent at 85%, recovery below 25% after a warning, at least 20 simulated minutes between non-urgent alerts, and the existing LOW-confidence confirmation rule unchanged.
- `AlertPolicy` is a pure status transition and alert decision. It uses `ON_TRACK`, `AT_RISK`, `URGENT`, `MISSED` and `CONNECTED`; retains the 40%-to-25% hysteresis band; suppresses duplicate `(run,type,step)` alert IDs; applies the 20-minute spacing except to urgent alerts; and emits recovery only after a warning/urgent alert. Definite missed/connected status comes from the predictor's definite result. A final MISSED/CONNECTED email requires a WARNING/URGENT alert created before the connecting train's reported/estimated departure; otherwise the terminal state remains available in-app without a terminal email.
- A low-confidence warning/urgent decision requires at least two distinct useful train/station observation events and the current risk must still meet that alert tier. The wait is waived when the scheduled connecting departure is less than 60 minutes away.
- `Predictor.assess` uses one Monte Carlo draw per future for both connection trains and reuses that same future's first-train arrival and transfer draw for every backup catch estimate. It lists eligible backup trains in timetable order, respecting origin running days. `BackupRecommendation` picks the first service with at least an 80% catch chance; otherwise it picks the highest chance and flags it as uncertain. An empty list is handled without inventing a service.
- Alert messages give connection miss risk and reason, a selected backup's number/name/scheduled and expected departure/catch chance (or clearly state no later backup), reading age, and always append `Seat availability not checked. Simulated data.`
- `Reading` now labels synthetic non-stop readings as `CHECKPOINT`, records the real adjacent timetable station codes and section progress, and does not invent a station name. `MockProvider` interpolates checkpoint event times and delay about every 50 km, then applies the same seeded missing, late, repeated and rounded-feed behavior as station readings. The predictor starts from the latest checkpoint and simulates only the remaining fraction of that section plus later sections. The side-by-side simulator CLI identifies checkpoint rows explicitly.
- Review command: `java -cp core\target\classes com.fogmode.core.simulator.AlertHistoryCli` (fog 0.7, gap 0.6, 10-minute checks). It reruns the original five seeds `42, 123, 511, 3000, 3005` plus `117, 218, 404, 505, 808`; full output is regenerated by the command. For seeds 42 and 3005 it prints every risk sample from 20:00 IST through 60 minutes after the actual second-train departure.

### Baseline ten-run outcomes using the original 60% warning threshold

| Seed | Result | Actual 12306 DDU departure | Warning before departure |
| ---: | --- | --- | --- |
| 42 | MISSED | Dec 19 01:40 | None; warning at 02:00 (20 min after departure) |
| 123 | CONNECTED | Dec 19 01:47 | None; no terminal email sent |
| 511 | CONNECTED | Dec 19 01:49 | None |
| 3000 | CONNECTED | Dec 19 02:02 | None |
| 3005 | MISSED | Dec 19 01:55 | None; urgent warning at 02:00 (4 min after departure) |
| 117 | CONNECTED | Dec 19 01:40 | None |
| 218 | CONNECTED | Dec 19 03:21 | None |
| 404 | CONNECTED | Dec 19 01:40 | None |
| 505 | CONNECTED | Dec 19 02:18 | None |
| 808 | MISSED | Dec 19 01:40 | None; no warning was sent |

With the original 60% limit, 0/3 missed journeys were warned at least 30 minutes before departure; none had any advance warning. Seeds 42 and 3005 received warnings after departure; seed 808 did not cross the threshold. Seven connected runs received no warning or terminal email.

### Final ten-run histories using the approved 40% warning threshold

| Seed | Result | Actual 12306 DDU departure | Advance warning |
| ---: | --- | --- | --- |
| 42 | MISSED | Dec 19 01:40 | 340 min before (warning at Dec 18 20:00) |
| 123 | CONNECTED | Dec 19 01:47 | None |
| 511 | CONNECTED | Dec 19 01:49 | None |
| 3000 | CONNECTED | Dec 19 02:02 | None |
| 3005 | MISSED | Dec 19 01:55 | None; urgent warning 4 min after departure |
| 117 | CONNECTED | Dec 19 01:40 | None |
| 218 | CONNECTED | Dec 19 03:21 | None |
| 404 | CONNECTED | Dec 19 01:40 | None |
| 505 | CONNECTED | Dec 19 02:18 | None |
| 808 | MISSED | Dec 19 01:40 | 190 min before (warning at Dec 18 22:30) |

Under the approved 40% limit, 2/3 missed journeys in this sample received warnings at least 30 minutes before 12306 left, and none of the seven connected runs received an email alert. Seed 123's final CONNECTED result remained app-only because it had no earlier warning.

The emitted alert history under the approved settings was:

- Seed 42: 20:00 WARNING at 46% risk, then 02:20 URGENT at 100%. Its first warning was 340 minutes before departure.
- Seed 3005: 02:00 URGENT at 91%, four minutes after departure; no advance warning was sent.
- Seed 808: 22:30 WARNING at 45% risk, 190 minutes before departure.
- Seeds 123, 511, 3000, 117, 218, 404 and 505: no email alerts. There were no final CONNECTED emails without a prior warning.

### Ten-minute risk timeline: seed 42

Actual 12306 departure: Dec 19 01:40 IST. First 60%+ estimate was Dec 19 02:00 (80.8%, MEDIUM confidence, freshest reading 27 minutes old), 20 minutes after departure.

| Simulated time (IST) | Risk | Confidence | Last useful reading age |
| --- | ---: | --- | ---: |
| Dec 18 20:00 | 46.4% | HIGH | 18 min |
| Dec 18 20:10 | 46.1% | HIGH | 28 min |
| Dec 18 20:20 | 45.0% | HIGH | 38 min |
| Dec 18 20:30 | 44.7% | HIGH | 48 min |
| Dec 18 20:40 | 45.9% | MEDIUM | 58 min |
| Dec 18 20:50 | 45.8% | MEDIUM | 68 min |
| Dec 18 21:00 | 44.7% | MEDIUM | 78 min |
| Dec 18 21:10 | 44.3% | MEDIUM | 88 min |
| Dec 18 21:20 | 46.4% | MEDIUM | 46 min |
| Dec 18 21:30 | 40.8% | HIGH | 7 min |
| Dec 18 21:40 | 44.0% | HIGH | 9 min |
| Dec 18 21:50 | 44.2% | HIGH | 19 min |
| Dec 18 22:00 | 43.7% | HIGH | 6 min |
| Dec 18 22:10 | 43.5% | HIGH | 16 min |
| Dec 18 22:20 | 42.9% | HIGH | 26 min |
| Dec 18 22:30 | 43.0% | HIGH | 36 min |
| Dec 18 22:40 | 34.2% | HIGH | 26 min |
| Dec 18 22:50 | 36.2% | HIGH | 36 min |
| Dec 18 23:00 | 35.0% | MEDIUM | 46 min |
| Dec 18 23:10 | 34.8% | MEDIUM | 56 min |
| Dec 18 23:20 | 35.3% | MEDIUM | 66 min |
| Dec 18 23:30 | 35.2% | MEDIUM | 76 min |
| Dec 18 23:40 | 34.3% | MEDIUM | 86 min |
| Dec 18 23:50 | 53.8% | HIGH | 8 min |
| Dec 19 00:00 | 53.4% | HIGH | 18 min |
| Dec 19 00:10 | 54.2% | HIGH | 28 min |
| Dec 19 00:20 | 54.2% | HIGH | 38 min |
| Dec 19 00:30 | 55.4% | HIGH | 48 min |
| Dec 19 00:40 | 53.8% | MEDIUM | 58 min |
| Dec 19 00:50 | 54.1% | MEDIUM | 68 min |
| Dec 19 01:00 | 53.7% | MEDIUM | 78 min |
| Dec 19 01:10 | 53.7% | MEDIUM | 88 min |
| Dec 19 01:20 | 52.5% | MEDIUM | 98 min |
| Dec 19 01:30 | 53.5% | MEDIUM | 108 min |
| Dec 19 01:40 | 54.1% | MEDIUM | 118 min |
| Dec 19 01:50 | 53.9% | MEDIUM | 128 min |
| Dec 19 02:00 | 80.8% | MEDIUM | 27 min |
| Dec 19 02:10 | 81.0% | MEDIUM | 37 min |
| Dec 19 02:20 | 100.0% | HIGH | 38 min |
| Dec 19 02:30 | 100.0% | HIGH | 3 min |
| Dec 19 02:40 | 100.0% | HIGH | 13 min |

Before departure, risk stayed below 60% (peaking at 55.4%). A fresh checkpoint or station report moved the estimate above 60% only after 12306 had left. Checkpoint readings reduced the stale-feed gap; they did not predict the later sharp change early enough in this run.

### Ten-minute risk timeline: seed 3005

Actual 12306 departure: Dec 19 01:55 IST. First 60%+ estimate was Dec 19 02:00 (90.8%, HIGH confidence, freshest reading 14 minutes old), 5 minutes after departure; the emitted urgent alert says 4 minutes after because it was created at the step's exact simulated timestamp.

| Simulated time (IST) | Risk | Confidence | Last useful reading age |
| --- | ---: | --- | ---: |
| Dec 18 20:00 | 27.8% | MEDIUM | 31 min |
| Dec 18 20:10 | 28.7% | HIGH | 5 min |
| Dec 18 20:20 | 28.1% | HIGH | 15 min |
| Dec 18 20:30 | 28.5% | HIGH | 25 min |
| Dec 18 20:40 | 29.0% | HIGH | 3 min |
| Dec 18 20:50 | 27.8% | HIGH | 13 min |
| Dec 18 21:00 | 27.3% | HIGH | 23 min |
| Dec 18 21:10 | 27.8% | MEDIUM | 33 min |
| Dec 18 21:20 | 28.3% | MEDIUM | 43 min |
| Dec 18 21:30 | 29.0% | MEDIUM | 53 min |
| Dec 18 21:40 | 27.2% | MEDIUM | 63 min |
| Dec 18 21:50 | 28.2% | MEDIUM | 73 min |
| Dec 18 22:00 | 28.0% | MEDIUM | 83 min |
| Dec 18 22:10 | 28.7% | MEDIUM | 29 min |
| Dec 18 22:20 | 30.8% | MEDIUM | 39 min |
| Dec 18 22:30 | 30.1% | MEDIUM | 49 min |
| Dec 18 22:40 | 34.4% | HIGH | 23 min |
| Dec 18 22:50 | 35.1% | MEDIUM | 33 min |
| Dec 18 23:00 | 30.9% | HIGH | 12 min |
| Dec 18 23:10 | 32.0% | HIGH | 22 min |
| Dec 18 23:20 | 30.6% | MEDIUM | 32 min |
| Dec 18 23:30 | 31.5% | HIGH | 12 min |
| Dec 18 23:40 | 32.1% | HIGH | 22 min |
| Dec 18 23:50 | 31.9% | MEDIUM | 32 min |
| Dec 19 00:00 | 31.7% | MEDIUM | 42 min |
| Dec 19 00:10 | 32.7% | MEDIUM | 52 min |
| Dec 19 00:20 | 30.7% | MEDIUM | 62 min |
| Dec 19 00:30 | 31.8% | MEDIUM | 72 min |
| Dec 19 00:40 | 35.1% | MEDIUM | 4 min |
| Dec 19 00:50 | 34.6% | MEDIUM | 14 min |
| Dec 19 01:00 | 34.7% | MEDIUM | 24 min |
| Dec 19 01:10 | 33.1% | MEDIUM | 34 min |
| Dec 19 01:20 | 34.4% | MEDIUM | 44 min |
| Dec 19 01:30 | 34.0% | MEDIUM | 54 min |
| Dec 19 01:40 | 32.4% | MEDIUM | 22 min |
| Dec 19 01:50 | 33.0% | LOW | 32 min |
| Dec 19 02:00 | 90.8% | HIGH | 14 min |
| Dec 19 02:10 | 89.2% | HIGH | 24 min |
| Dec 19 02:20 | 100.0% | HIGH | 31 min |
| Dec 19 02:30 | 100.0% | HIGH | 41 min |
| Dec 19 02:40 | 100.0% | HIGH | 27 min |
| Dec 19 02:50 | 100.0% | MEDIUM | 37 min |

Risk stayed below 36% before the actual departure and fell to 33.0% at 01:50, so neither the original 60% threshold nor the low-confidence bypass produced an advance warning. The next report made risk jump to 90.8% after 12306 had left.

### Threshold trade-off and approved setting

The CLI makes a hypothetical first-warning comparison on the same 10-minute risk snapshots; these are not changed policy results. LOW-confidence snapshots count only if two useful readings are present or the scheduled departure is under 60 minutes away.

| Hypothetical warning threshold | Missed runs warned >=30 min early | Missed runs warned <30 min early | Connected runs that would warn |
| ---: | ---: | ---: | ---: |
| 60% (original) | 0/3 | 0/3 | 0/7 |
| 50% | 1/3 | 0/3 | 0/7 |
| 40% (approved/current) | 2/3 | 0/3 | 0/7 |
| 30% | 3/3 | 0/3 | 7/7 |

The user approved 40% warning and 25% recovery. In this ten-seed sample this catches 2/3 misses at least 30 minutes early without warnings on the seven successful runs; 30% catches all three misses but warns on all seven successful runs. Urgent remains 85%, spacing remains 20 minutes, and the LOW-confidence confirmation rule is unchanged.

- Tests cover approved threshold boundaries, risk hysteresis, urgent cooldown bypass, non-urgent spacing, recovery only after a warning, LOW-confidence confirmation and short-time bypass, duplicate IDs, no-backup behavior, backup selection, terminal email suppression without a prior pre-departure warning, checkpoint update gaps/repeats/lateness, and checkpoint predictor use. Final full test result: `.\mvnw.cmd test` — `BUILD SUCCESS`; 51 tests passed, 0 failures, 0 errors across the full Maven reactor. No new library was added.
- Phase 5 is `DONE`. The user approved the limits, checkpoint documentation, terminal-email rule and Phase 5 completion. `SPEC.md`, `README.md`, `CREDITS.md` and this progress record are updated.

## Phase 6 accuracy evaluation

- Test journeys: seeds 100001–101000 (1,000 journeys), evenly cycling ten fog values from 0.0–0.9 and six data-gap values from 0.0–1.0. Predictions were made 60 minutes before scheduled DDU arrival; training history uses seeds 1–2000 only.
- Outputs: `evaluation/results.json` and `evaluation/RESULTS.md`. They state the exact repeat command and that this is accuracy on simulated data only, with training history and test truth from the same simulator.
- Overall Brier: predictor 0.100585; last-delay baseline 0.129000; training-average baseline 0.131764. Training average miss rate: 16.6%.
- Calibration: every risk bin with at least 30 journeys is within 15 percentage points; the largest such gap is 9.5 points in the 30–40% bin.
- Data-gap Brier: LOW 0.091375 (340), MEDIUM 0.103112 (340), HIGH 0.107685 (320).
- Alerts at the single prediction checkpoint: 156 misses; 66 (42.3%) warned before departure; median warning lead 91 minutes; 47/113 warnings (41.6%) were false alarms.
- Of 90 missed journeys without an advance warning, checkpoint risk was below 25% for 32 and 25% to below 40% for 58. None were at least 40% and held by the LOW-confidence rule. The report states lower alert limits catch more misses but cause more false alarms.
- The predictor Brier beat both baselines and all sufficiently populated calibration bins passed the 15-point check. The user pre-approved acceptance under these conditions; no predictor tuning was performed.
- Reproducibility: two consecutive evaluation runs had identical hashes: JSON `720B37D319FA757955FA1B767B36F1764EFC2EDD653E2FC523382943D3AE6AB6`; Markdown `F89B11A1F5D88894C785E1320FAD7C80DB0B9C4CE8DF864FA8C9ACD0480F9F27`.
- Final full Maven suite: `BUILD SUCCESS`; 54 tests passed, 0 failures, 0 errors.

## Known problems

- Exact hackathon opening time and submission deadline time are pending confirmation; 6:00 PM IST on 20 December 2026 is provisional.
- Judging criteria are not available yet.
- Java 21, AWS CLI and SAM CLI are not installed in the checked environment. Maven itself is not installed; `mvnw.cmd` is included and downloads Maven and dependencies on first use. Java 25 is available locally.
- Timetable sources are public secondary sources, not NTES; current source conflicts and the selected values are recorded above. The schedules may change after the checked-on date.
