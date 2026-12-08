package sruu.agents;

import java.util.LinkedHashSet;
import java.util.Set;

import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import sruu.ontology.CorridorClosed;
import sruu.ontology.CorridorOpen;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.RequestCorridor;
import sruu.utils.Capabilities;
import sruu.utils.Logger;

/**
 * Traffic controller: on REQUEST(RequestCorridor) from the Dispatcher it opens an emergency corridor and
 * BROADCASTS INFORM(CorridorOpen) with an expiry time to every emergency unit (found through the DF);
 * a WakerBehaviour broadcasts INFORM(CorridorClosed) when the timeout elapses.
 */
public class TrafficControllerAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;

    @Override
    protected void setup() {
        initOntology();
        registerServices("Traffic Corridor Management", Capabilities.TRAFFIC_CONTROL);
        directory.subscribe(Capabilities.MEDICAL, Capabilities.FIRE, Capabilities.CROWD_CONTROL,
                Capabilities.BIOHAZARD_CONTAINMENT, Capabilities.INCIDENT_LOGGER);
        Logger.info("Traffic Controller ready: " + getLocalName());

        final MessageTemplate t = MessageTemplate.and(MessageTemplate.MatchOntology(EmergencyOntology.NAME),
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(t);
                if (msg == null) { block(); return; }
                Object c = extract(msg);
                if (c instanceof RequestCorridor) open((RequestCorridor) c, msg.getSender());
            }
        });
    }

    private Set<AID> allUnits() {
        Set<AID> units = new LinkedHashSet<AID>();
        for (String cap : new String[] { Capabilities.MEDICAL, Capabilities.FIRE, Capabilities.CROWD_CONTROL,
                Capabilities.BIOHAZARD_CONTAINMENT }) {
            units.addAll(directory.get(cap));
        }
        return units;
    }

    private void open(final RequestCorridor rc, AID dispatcher) {
        final long expires = System.currentTimeMillis() + rc.getTtlMs();
        CorridorOpen co = new CorridorOpen();
        co.setIncidentId(rc.getIncidentId());
        co.setUnit(rc.getUnit());
        co.setExpiresAt(expires);
        for (AID unit : allUnits()) sendPredicate(ACLMessage.INFORM, unit, co, "CORRIDOR-" + rc.getIncidentId());
        sendPredicate(ACLMessage.INFORM, dispatcher, co, "CORRIDOR-" + rc.getIncidentId());
        audit("CORRIDOR_OPENED", rc.getIncidentId(), "corridor (" + rc.getFromX() + "," + rc.getFromY() + ") -> ("
                + rc.getToX() + "," + rc.getToY() + ") for " + rc.getUnit() + ", expires in " + rc.getTtlMs() + " ms");

        addBehaviour(new WakerBehaviour(this, rc.getTtlMs()) {
            private static final long serialVersionUID = 1L;
            @Override
            protected void onWake() {
                CorridorClosed cc = new CorridorClosed();
                cc.setIncidentId(rc.getIncidentId());
                cc.setUnit(rc.getUnit());
                for (AID unit : allUnits()) sendPredicate(ACLMessage.INFORM, unit, cc, "CORRIDOR-" + rc.getIncidentId());
                audit("CORRIDOR_CLOSED", rc.getIncidentId(), "corridor for " + rc.getUnit() + " expired");
            }
        });
    }
}
