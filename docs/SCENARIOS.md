# Simulation scenarios

The project package provides three JADE launch configurations and matching shell/batch scripts.

## Scenario 1 — Simultaneous incidents

Starts two incidents close together:

- FIRE, severity 3, detected at the configured sensor position
- MEDICAL, severity 4, detected at another configured sensor position

The scenario includes two hospitals, two ambulances, two firefighters, police units, a BCU, dispatcher, coordinator, traffic controller and logger. Its purpose is to demonstrate handling simultaneous incidents of different types.

## Scenario 2 — Resource conflict

Starts two FIRE incidents with different severities while one firefighter has a delayed service-entry time. The scenario is designed to demonstrate resource conflict handling, pre-emption, mission abort and dynamic reassignment.

## Scenario 3 — Full mission mix

Combines several incident types:

- FIRE
- MEDICAL
- STRUCTURAL_COLLAPSE
- BIOHAZARD
- CRYOGENIC_LEAK

It configures two hospitals with limited beds and a discharge interval, multiple response units and multiple sensors. It is intended to exercise the complete mission mix and generate the Logger report.

## Running a scenario

Use the matching Eclipse launch configuration or script from the project root:

- `Scenario_1.launch` / `run_scenario1.sh` / `run_scenario1.bat`
- `Scenario_2.launch` / `run_scenario2.sh` / `run_scenario2.bat`
- `Scenario_3.launch` / `run_scenario3.sh` / `run_scenario3.bat`

Scenario startup arguments are also stored in `scenarios/` as text files for inspection.
