# Setup and execution

## Prerequisites

- Java Development Kit (JDK) 8 or later
- JADE 4.6 JAR
- Eclipse Java tooling (optional)

The project package includes Eclipse metadata files (`.project`, `.classpath`) and launch configurations. The classpath expects the JADE dependency at `lib/jade.jar`.

## Eclipse

1. Open Eclipse.
2. Choose **File → Import → Existing Projects into Workspace**.
3. Select the extracted SRUU project directory.
4. Confirm that the JRE and `lib/jade.jar` entries are valid in **Java Build Path**.
5. Run `Scenario_1.launch`, `Scenario_2.launch` or `Scenario_3.launch`.

## Linux/macOS

From the project root:

```sh
chmod +x run_scenario1.sh run_scenario2.sh run_scenario3.sh
./run_scenario1.sh
```

Replace the final command with `./run_scenario2.sh` or `./run_scenario3.sh` to run another scenario.

## Windows

From the project root, run:

```bat
run_scenario1.bat
```

Use `run_scenario2.bat` or `run_scenario3.bat` for the other scenarios.

## Scenario parameters

The launch scripts pass JADE agent startup arguments. Sensor arguments follow the documented pattern:

```text
(x, y, TYPE-SEVERITY-DELAYms, ...)
```

Example: `(2,8,FIRE-3-4000)`.

Unit arguments:

```text
(x, y [, service_entry_delay_ms])
```

Hospital arguments:

```text
(name, x, y, beds [, discharge_interval_ms])
```

## Runtime output

The supplied Arabic guide says that the application writes `sruu_audit.log`, `sruu_audit.csv` and `sruu_report.txt` under `logs/`. These files are produced by executing the simulation.
