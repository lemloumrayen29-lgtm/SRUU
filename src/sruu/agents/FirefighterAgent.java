package sruu.agents;

import sruu.utils.Capabilities;

/**
 * Fire truck: DF capabilities FIRE and RESCUE. Carries a finite water reserve: when it is exhausted before the
 * fire is out, the unit stops, tells the Dispatcher with INFORM ABORT and goes back to refill.
 */
public class FirefighterAgent extends EmergencyUnitAgent {
    private static final long serialVersionUID = 1L;

    @Override protected String unitKind() { return "FIREFIGHTER"; }
    @Override protected String[] capabilities() { return new String[] { Capabilities.FIRE, Capabilities.RESCUE }; }
    @Override protected String serviceName() { return "Fire and Rescue Service"; }

    @Override
    protected boolean consumeResource() {
        int sev = incident == null ? 1 : incident.getSeverity();
        resource = Math.max(0.0, resource - (0.03 + 0.01 * sev));
        return resource <= 0.0;
    }
}
