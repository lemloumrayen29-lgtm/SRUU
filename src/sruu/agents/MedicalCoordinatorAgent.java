package sruu.agents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import sruu.ontology.AdmitPatient;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.HospitalAssignment;
import sruu.ontology.HospitalStatus;
import sruu.ontology.RequestHospital;
import sruu.ontology.Saturation;
import sruu.utils.Capabilities;
import sruu.utils.Logger;

/**
 * Broker between ambulances and hospitals. Keeps a registry of hospitals (position, free beds) fed by
 * INFORM(HospitalStatus). A single CyclicBehaviour serves REQUEST(RequestHospital) by trying the NEAREST hospital
 * with free beds (AdmitPatient -> AGREE/REFUSE); if every hospital is full it answers FAILURE to the ambulance and
 * alerts the Dispatcher (INFORM Saturation).
 */
public class MedicalCoordinatorAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;

    static class Hosp {
        String name; AID aid; int x, y, beds, capacity;
    }

    static class Pending {
        ACLMessage original; String incidentId; int px, py;
        List<Hosp> candidates = new ArrayList<Hosp>(); int index;
        AID ambulance;
    }

    private final Map<String, Hosp> registry = new HashMap<String, Hosp>();
    private final Map<String, Pending> pending = new HashMap<String, Pending>();
    private int seq = 0;

    @Override
    protected void setup() {
        initOntology();
        registerServices("Medical Coordination Service", Capabilities.MEDICAL_COORDINATION);
        directory.subscribe(Capabilities.DISPATCHER, Capabilities.INCIDENT_LOGGER);
        Logger.info("Medical Coordinator ready: " + getLocalName());

        final MessageTemplate t = MessageTemplate.MatchOntology(EmergencyOntology.NAME);
        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(t);
                if (msg == null) { block(); return; }
                int p = msg.getPerformative();
                if (p == ACLMessage.AGREE || p == ACLMessage.REFUSE) { onAdmitReply(msg); return; }
                Object c = extract(msg);
                if (c instanceof HospitalStatus) onStatus((HospitalStatus) c, msg.getSender());
                else if (c instanceof RequestHospital) onRequest((RequestHospital) c, msg);
            }
        });
    }

    private void onStatus(HospitalStatus st, AID sender) {
        Hosp h = registry.get(st.getName());
        if (h == null) {
            h = new Hosp();
            registry.put(st.getName(), h);
            Logger.info("Registry: hospital " + st.getName() + " at (" + st.getX() + "," + st.getY() + "), beds=" + st.getBeds());
        }
        h.name = st.getName(); h.aid = sender; h.x = st.getX(); h.y = st.getY();
        h.beds = st.getBeds(); h.capacity = st.getCapacity();
    }

    private void onRequest(RequestHospital rq, ACLMessage msg) {
        Pending p = new Pending();
        p.original = msg;
        p.incidentId = rq.getIncidentId();
        p.px = rq.getX();
        p.py = rq.getY();
        p.ambulance = msg.getSender();
        for (Hosp h : registry.values()) if (h.beds > 0) p.candidates.add(h);
        final int px = p.px, py = p.py;
        Collections.sort(p.candidates, new Comparator<Hosp>() {
            @Override public int compare(Hosp a, Hosp b) {
                return Integer.compare(Math.abs(a.x - px) + Math.abs(a.y - py), Math.abs(b.x - px) + Math.abs(b.y - py));
            }
        });
        tryNext(p);
    }

    private void tryNext(Pending p) {
        if (p.index >= p.candidates.size()) {
            sendText(ACLMessage.FAILURE, p.ambulance, "SATURATED", "HOSP-" + p.incidentId);
            audit("SATURATION", p.incidentId, "all hospitals are full: no bed for the patient of " + p.incidentId);
            AID dispatcher = directory.first(Capabilities.DISPATCHER);
            if (dispatcher != null) {
                Saturation s = new Saturation();
                s.setDetail("all hospitals saturated (incident " + p.incidentId + ")");
                sendPredicate(ACLMessage.INFORM, dispatcher, s, "SATURATION");
            }
            return;
        }
        Hosp h = p.candidates.get(p.index++);
        String conv = "ADMIT-" + (++seq);
        pending.put(conv, p);
        h.beds = Math.max(0, h.beds - 1);   // optimistic reservation, corrected by the next HospitalStatus
        AdmitPatient ap = new AdmitPatient();
        ap.setIncidentId(p.incidentId);
        sendAction(ACLMessage.REQUEST, h.aid, ap, conv);
    }

    private void onAdmitReply(ACLMessage reply) {
        Pending p = pending.remove(reply.getConversationId());
        if (p == null) return;
        Hosp h = null;
        for (Hosp x : registry.values()) if (x.aid != null && x.aid.equals(reply.getSender())) h = x;
        if (reply.getPerformative() == ACLMessage.AGREE && h != null) {
            HospitalAssignment ha = new HospitalAssignment();
            ha.setIncidentId(p.incidentId);
            ha.setHospital(h.name);
            ha.setX(h.x);
            ha.setY(h.y);
            sendPredicate(ACLMessage.INFORM, p.ambulance, ha, "HOSP-" + p.incidentId);
        } else {
            if (h != null) h.beds = 0;
            tryNext(p);
        }
    }
}
