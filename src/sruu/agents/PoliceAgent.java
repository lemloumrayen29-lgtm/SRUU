package sruu.agents;

import java.util.LinkedList;

import sruu.model.Position;
import sruu.utils.Capabilities;

/**
 * Police unit: DF capabilities CROWD_CONTROL and PERIMETER. Patrols around its base while idle
 * (random waypoints, incremental moves); secures perimeters and unlocks access for other units.
 */
public class PoliceAgent extends EmergencyUnitAgent {
    private static final long serialVersionUID = 1L;
    private int idleTicks = 0;

    @Override protected String unitKind() { return "POLICE"; }
    @Override protected String[] capabilities() { return new String[] { Capabilities.CROWD_CONTROL, Capabilities.PERIMETER }; }
    @Override protected String serviceName() { return "Police and Perimeter Security"; }
    @Override protected int workDuration(sruu.ontology.IncidentInfo inc) { return 8 + 2 * inc.getSeverity(); }

    @Override
    protected void onIdleTick() {
        if (!path.isEmpty()) { stepAlongPath(); return; }
        if (++idleTicks % 4 == 0) {
            Position target = randomCellNear(home, 3);
            if (target != null) {
                LinkedList<Position> r = route(position, target);
                path.addAll(r);
            }
        }
    }
}
