
# SRUU — Urban Emergency Response System (JADE)

SRUU is a multi-agent system developed using JADE 4.6. It simulates how emergency services work together to respond to different types of incidents in a virtual city with a 12×12 grid.

The project is ready to be imported into Eclipse. The project name is `SRUU-Complete`. The code is compatible with Java 8 and later versions. It has also been tested with Java 21.

## 1. How to Run the Project

### Using Eclipse

1. Open Eclipse and select `File → Import → Existing Projects into Workspace`.
2. Select the project folder.
3. Make sure that `lib/jade.jar` is included in the Build Path. It is already configured in `.classpath`.
4. Right-click on one of the following launch files and select **Run As**:

- `Scenario_1.launch`: Simulates two incidents at the same time (FIRE and MEDICAL).
- `Scenario_2.launch`: Tests resource conflicts, preemption, cancellation and reassignment.
- `Scenario_3.launch`: Runs a complete scenario and generates a final report.

### Running without Eclipse

You can also use these files:

- `run_scenario1.bat` or `run_scenario1.sh`
- `run_scenario2.bat` or `run_scenario2.sh`
- `run_scenario3.bat` or `run_scenario3.sh`

These scripts compile and run the project.

### Log Files

All log files are saved in the `logs/` folder at the root of the project:

- `sruu_audit.log`: General system log.
- `sruu_audit.csv`: Log data in CSV format.
- `sruu_report.txt`: Final report with system results.

The report is also displayed in the Console when all incidents are finished.

**Note:** To see messages in the JADE Sniffer, start monitoring before the first incident. Incidents normally start after 3–4 seconds. You can also increase the delay in the sensor arguments, for example: `FIRE-3-30000`.

## 2. Agents and Their Roles

The system contains 10 agent types. Each agent has a specific responsibility.

| Agent | Main Role | DF Service |
|---|---|---|
| SensorAgent | Detects incidents at fixed positions and sends an `INFORM(Alert)` message. | — |
| DispatcherAgent | Manages missions using Contract Net, evaluates offers and reassigns units when necessary. | DISPATCHER |
| AmbulanceAgent | Handles medical incidents and transports patients to hospitals using an FSM. | MEDICAL |
| FirefighterAgent | Handles fire incidents, manages water resources and can send an `INFORM ABORT` message. | FIRE, RESCUE |
| PoliceAgent | Controls the area, manages security and patrols when there are no active missions. | CROWD_CONTROL, PERIMETER |
| BCUAgent | Handles biological and cryogenic leaks. | BIOHAZARD_CONTAINMENT |
| MedicalCoordinatorAgent | Manages hospital information, available beds and patient direction. | MEDICAL_COORDINATION |
| HospitalAgent | Manages the actual number of beds and accepts or rejects patients. | HOSPITAL |
| TrafficControllerAgent | Creates emergency routes with a limited time period. | TRAFFIC_CONTROL |
| LoggerAgent | Records system events and generates performance reports. | INCIDENT_LOGGER |

## 3. How the Project Meets the Requirements

| Requirement | Implementation |
|---|---|
| Contract Net Protocol | Uses `ContractNetInitiator` and `ContractNetResponder`. The process includes CFP, PROPOSE, ACCEPT_PROPOSAL, REJECT_PROPOSAL, INFORM and FAILURE. There is one negotiation for each mission slot. |
| Ontology | `sruu.ontology.EmergencyOntology` uses BeanOntology and FIPA-SL. It contains 17 concepts, including Alert, Offer, Respond and MissionReport. |
| Utility Function | `sruu.decision.UtilityFunction` evaluates distance, arrival time, incident type compatibility and available resources. |
| Dynamic agent discovery | Agents discover each other through the DF using `ProviderDirectory`. There are no fixed agent names in the discovery process. |
| No active waiting | The project does not use `Thread.sleep()` or `while(true)`. It uses JADE behaviours such as CyclicBehaviour, TickerBehaviour and WakerBehaviour. |
| Communication through ACL | Positions are exchanged through ACL messages using Offer and MissionReport. They are not shared through public variables. |
| Agent movement | Each unit uses a TickerBehaviour to move step by step. It can move two steps inside an emergency corridor. |
| Reassignment | The system can reassign a mission when a better unit is available, a unit is interrupted, an acceptance fails or a higher-priority incident appears. |
| Deadlock prevention | Uses limited queues, waiting time limits for police and hospitals, and a minimum commitment time before preemption. |
| Logging | The LoggerAgent creates log files and a final report containing response time, unresolved incidents, cancellations and other results. |

## 4. Utility Function

The Dispatcher uses a utility function to compare available units and select the most suitable one.

The formula is:

`U = wD × D + wE × E + wM × M + wL × (1 − L)`

Where:

- **D:** Distance score = `1 − distance / 22`
- **E:** Estimated arrival time score = `1 − ETA / 40` (ETA is calculated in ticks using the BFS pathfinding algorithm).
- **M:** Compatibility between the unit and incident type, multiplied by its available resources.
- **L:** Current workload of the unit.
- **wD, wE, wM and wL:** Weights used in the calculation.

The weights depend on the incident severity:

`σ = (severity − 1) / 4`

The weights are:

- `wD = 0.20`
- `wM = 0.30`
- `wE = 0.25 + 0.20σ`
- `wL = 0.25 − 0.20σ`

The sum of all weights is always equal to 1.

When an offer requires interrupting a unit that is already working on another mission, its utility score is multiplied by 0.70. The system only accepts this preemption if the new incident has a severity at least two levels higher than the current one.

## 5. Agent Parameters

The agents receive their initial information through arguments.

**Emergency units:**

`(x, y [, service_entry_delay_ms])`

**Sensors:**

`(x, y, TYPE-SEVERITY-DELAYms, ...)`

Example:

`(2, 8, FIRE-3-4000)`

**Hospitals:**

`(name, x, y, beds [, discharge_period_ms])`

These parameters make it possible to change positions, resources and delays without modifying the source code.

## 6. Project Limitations

There are still some limitations in the current version:

- The city map and obstacles are fixed in `CityMap`.
- The utility weights were selected manually and have not been experimentally optimized.
- There is no graphical interface for the city map. Agent activities and system results are displayed in the Console and log files.

The project is mainly an educational simulation designed to demonstrate communication, coordination and decision-making between multiple JADE agents.
