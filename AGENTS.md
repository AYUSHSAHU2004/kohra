# Working rules

- At the start of every phase, read `AGENTS.md`, `SPEC.md` and `PROGRESS.md`, then run the tests. If the previous phase is not marked `DONE` (or `SKIPPED` by me), or its tests fail, stop and tell me.
- Do only the phase I asked for. Do not start the next one.
- When you need something from me, print a heading `INPUT NEEDED`, ask everything in one numbered message, give a recommended default for each, and stop. Never invent my answer. Record my answers in `PROGRESS.md`.
- Stop and ask before changing `SPEC.md`, adding a dependency not in the spec, deleting files you did not create, or doing anything that costs money.
- Never ask for, print or store AWS keys, passwords or tokens. I run AWS sign-in and every deploy or delete command myself. Give me the exact command, and I will paste back the output.
- Never commit or push. Give me plain git commands. No AI attribution or Co-Authored-By lines in commits. Never backdate commits.
- No fake results. If something is untested, say so.
- If the same fix fails three times, stop, explain what you tried and ask me.
- Keep code simple and readable: I must be able to explain every file.
- End every phase by: (1) running all tests, (2) checking each item in that phase's `Done when` list and showing evidence, (3) updating `PROGRESS.md`, (4) listing new AI tools, libraries and licences in `CREDITS.md`, (5) giving me git commands, (6) explaining in under 10 lines what was built and how I can check it myself, and (7) stopping.

## Phase sequence

0. Setup
1. Train data
2. Simulator
3. Patchy readings
4. Predictor
5. Alerts
6. Accuracy test
7. AWS base
8. Simulator on AWS
9. Predictor on AWS
10. Live mode
11. React app
12. Demo mode
13. Final check
14. Video and writeup

Phase status and the current phase's `Done when` checks are tracked in `PROGRESS.md` and `SPEC.md`.
