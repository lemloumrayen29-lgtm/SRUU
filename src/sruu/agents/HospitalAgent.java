package sruu.agents;

import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import sruu.ontology.AdmitPatient;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.HospitalStatus;
import sruu.utils.Capabilities;
import sruu.utils.Config;
import sruu.utils.Logger;

/**
 * Hospital: owns its real bed count. Admits patients on REQUEST(AdmitPatient) from the Medical Coordinator
 * (AGREE / REFUSE), publishes its status (INFORM HospitalStatus) and discharges one patient periodically.
 * Args: name, x, y, beds [, dischargePeriodMs].
 */
public class HospitalAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;
    private String name;
    private int x, y, beds, capacity;
    private boolean dirty = true;
    private long dischargeMs = 15000;

    @Override
    protected void setup() {
        Object[] a = getArguments();
        name = a != null && a.length > 0 ? String.valueOf(a[0]) : getLocalName();
        x = a != null && a.length > 1 ? parse(a[1], 10) : 10;
        y = a != null && a.length > 2 ? parse(a[2], 10) : 10;
        capacity = beds = a != null && a.length > 3 ? parse(a[3], 5) : 5;
        if (a != null && a.length > 4) dischargeMs = parse(a[4], 15000);
        initOntology();
        registerServices("Hospital " + name, Capabilities.HOSPITAL);
        directory.subscribe(Capabilities.MEDICAL_COORDINATION, Capabilities.INCIDENT_LOGGER);
        Logger.info("Hospital " + name + " ready at (" + x + "," + y + ") with " + beds + " beds");

        final MessageTemplate t = MessageTemplate.and(MessageTemplate.MatchOntology(EmergencyOntology.NAME),
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(t);
                if (msg == null) { block(); return; }
                Object c = extract(msg);
                if (!(c instanceof AdmitPatient)) return;
                ACLMessage reply = msg.createReply();
                reply.setLanguage(null);
                if (beds > 0) {
                    beds--;
                    reply.setPerformative(ACLMessage.AGREE);
                    reply.setContent("ADMITTED beds=" + beds);
                    audit("PATIENT_ADMITTED", ((AdmitPatient) c).getIncidentId(),
                            name + " admits a patient; beds left=" + beds);
                } else {
                    reply.setPerformative(ACLMessage.REFUSE);
                    reply.setContent("FULL");
                }
                send(reply);
                dirty = true;
                publish();
            }
        });

        // heartbeat: (re)publishes the status, so a coordinator that starts later still learns about us
        addBehaviour(new TickerBehaviour(this, 4000) {
            private static final long serialVersionUID = 1L;
            @Override protected void onTick() { publish(); }
        });

        // a patient is discharged from time to time
        addBehaviour(new TickerBehaviour(this, dischargeMs) {
            private static final long serialVersionUID = 1L;
            @Override protected void onTick() {
                if (beds < capacity) { beds++; dirty = true; Logger.info(name + ": a patient was discharged, beds=" + beds); publish(); }
            }
        });
    }

    private void publish() {
        AID coordinator = directory.first(Capabilities.MEDICAL_COORDINATION);
        if (coordinator == null) return;
        HospitalStatus st = new HospitalStatus();
        st.setName(name);
        st.setX(x);
        st.setY(y);
        st.setBeds(beds);
        st.setCapacity(capacity);
        sendPredicate(ACLMessage.INFORM, coordinator, st, "HOSPITAL-STATUS");
        dirty = false;
    }

    private static int parse(Object v, int fb) {
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return fb; }
    }
}
