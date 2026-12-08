package sruu.agents;

import sruu.ontology.IncidentInfo;
import sruu.utils.Capabilities;

/** Biohazard Containment Unit: DF capability BIOHAZARD_CONTAINMENT (BIOHAZARD and CRYOGENIC_LEAK incidents). */
public class BCUAgent extends EmergencyUnitAgent {
    private static final long serialVersionUID = 1L;

    @Override protected String unitKind() { return "BCU"; }
    @Override protected String[] capabilities() { return new String[] { Capabilities.BIOHAZARD_CONTAINMENT }; }
    @Override protected String serviceName() { return "Biohazard Containment Unit"; }
    /** Containment is slower than ordinary interventions. */
    @Override protected int workDuration(IncidentInfo inc) { return 10 + 3 * inc.getSeverity(); }
}
