# Architecture

## System model

SRUU represents an urban emergency response system as a set of cooperating JADE agents. Sensors announce incidents, a dispatcher coordinates service units, specialist agents execute missions, and supporting agents manage hospitals, traffic and audit records.

The virtual environment is a 12 × 12 grid. The project contains separate packages for agents, behaviours, decision logic, environment, domain model, ontology and utilities.

## Agent responsibilities

- **SensorAgent** — creates incident alerts containing the incident type, severity, fixed coordinates and detection time.
- **DispatcherAgent** — discovers providers through the DF, initiates Contract Net negotiations, evaluates proposals and coordinates mission assignment/reassignment.
- **AmbulanceAgent** — executes medical missions and coordinates patient transfer.
- **FirefighterAgent** — responds to fire/rescue missions and can send an abort when it cannot continue.
- **PoliceAgent** — provides crowd-control and perimeter capabilities; patrols while idle.
- **BCUAgent** — handles biohazard and cryogenic leak containment.
- **MedicalCoordinatorAgent** — tracks hospital information and bed availability, selects a hospital and reports saturation.
- **HospitalAgent** — exposes hospital capacity and handles patient admission decisions.
- **TrafficControllerAgent** — manages temporary emergency corridors.
- **LoggerAgent** — observes incident events and writes audit and summary outputs.

## Coordination and communication

The project guide identifies FIPA Contract Net as the mission allocation protocol:

1. The dispatcher sends a CFP (Call for Proposals).
2. Candidate providers respond with PROPOSE.
3. The dispatcher accepts or rejects proposals.
4. Mission execution is reported through INFORM or FAILURE messages.

Agent capabilities are published through the JADE Directory Facilitator. The provider directory is implemented in `sruu.behaviours.ProviderDirectory`.

Domain messages and concepts are registered in `sruu.ontology.EmergencyOntology`, based on JADE's BeanOntology and FIPA-SL support. The ontology package contains incident alerts, offers, mission reports, hospital requests/assignments, corridor events and related concepts.

## Utility-based selection

The project guide documents the following utility expression:

```text
U = wD·D + wE·E + wM·M + wL·(1−L)
D = 1 − distance/22
E = 1 − ETA/40
M = typeMatch × (0.5 + 0.5 × resources)
L = workload
```

Severity-dependent weights are documented as:

```text
σ  = (severity − 1) / 4
wD = 0.20
wM = 0.30
wE = 0.25 + 0.20σ
wL = 0.25 − 0.20σ
```

The guide also documents a 0.70 multiplier for proposals that require pre-emption and a higher-severity threshold before such a proposal can be accepted. See `sruu.decision.UtilityFunction` for the implementation.

## Movement and deadlock mitigation

The project guide describes BFS pathfinding, incremental movement driven by JADE behaviours, temporary emergency corridors, bounded waits and a minimum commitment age before pre-emption. It also states that the agents use Cyclic, Ticker and Waker behaviours rather than active waiting loops.

## Audit output

The Logger agent records events and produces a text report and CSV/log outputs. The report metrics described in the supplied guide include response time, unresolved incidents and cancellations.
