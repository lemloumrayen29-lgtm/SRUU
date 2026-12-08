package sruu.agents;

import jade.core.AID;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import sruu.ontology.Alert;
import sruu.ontology.IncidentInfo;
import sruu.utils.Capabilities;
import sruu.utils.Logger;

/**
 * Sensor at a FIXED position (x,y) = the location of the incidents it detects.
 * Args: x, y, then any number of events "TYPE-SEVERITY-DELAYms" (e.g. FIRE-3-4000).
 * Each event is a WakerBehaviour (no sleeping): it sends INFORM(Alert) to the Dispatcher found via the DF.
 */
public class SensorAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;
    private int x, y, counter = 0;

    @Override
    protected void setup() {
        Object[] a = getArguments();
        x = a != null && a.length > 0 ? parse(a[0], 0) : 0;
        y = a != null && a.length > 1 ? parse(a[1], 0) : 0;
        initOntology();
        directory.subscribe(Capabilities.DISPATCHER, Capabilities.INCIDENT_LOGGER);
        Logger.info("Sensor " + getLocalName() + " installed at fixed position (" + x + "," + y + ")");

        for (int i = 2; a != null && i < a.length; i++) {
            String[] p = String.valueOf(a[i]).split("-");
            if (p.length < 3) { Logger.warning(getLocalName() + ": bad event spec " + a[i]); continue; }
            final String type = p[0].trim().toUpperCase();
            final int severity = parse(p[1], 3);
            long delay = parse(p[2].replace("ms", ""), 1000);
            addBehaviour(new WakerBehaviour(this, delay) {
                private static final long serialVersionUID = 1L;
                @Override
                protected void onWake() {
                    AID dispatcher = directory.first(Capabilities.DISPATCHER);
                    if (dispatcher == null) { reset(1000); return; }   // dispatcher not registered yet: try again later
                    IncidentInfo info = new IncidentInfo();
                    info.setId("INC-" + getLocalName().toUpperCase() + "-" + (++counter));
                    info.setType(type);
                    info.setSeverity(severity);
                    info.setX(x);
                    info.setY(y);
                    info.setDetectedAt(System.currentTimeMillis());
                    Alert alert = new Alert();
                    alert.setIncident(info);
                    sendPredicate(ACLMessage.INFORM, dispatcher, alert, "ALERT-" + info.getId());
                }
            });
        }
    }

    private static int parse(Object v, int fb) {
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return fb; }
    }
}
