package sruu.agents;

import jade.lang.acl.ACLMessage;
import jade.core.AID;
import sruu.model.Position;
import sruu.ontology.HospitalAssignment;
import sruu.ontology.IncidentInfo;
import sruu.ontology.RequestHospital;
import sruu.utils.Capabilities;

/**
 * Ambulance: DF capability MEDICAL. After treating the patient on scene, it asks the Medical Coordinator
 * (ACL REQUEST) which hospital to go to, drives there, hands the patient over, then returns to base.
 * While it carries a patient it refuses new missions.
 */
public class AmbulanceAgent extends EmergencyUnitAgent {
    private static final long serialVersionUID = 1L;
    private boolean carryingPatient = false;
    private String patientIncident;
    private IncidentInfo lastIncidentForTransport;   // incident whose patient is being transported

    @Override protected String unitKind() { return "AMBULANCE"; }
    @Override protected String[] capabilities() { return new String[] { Capabilities.MEDICAL }; }
    @Override protected String serviceName() { return "Ambulance Emergency Medical Service"; }
    @Override protected String[] extraSubscriptions() { return new String[] { Capabilities.MEDICAL_COORDINATION }; }
    @Override protected boolean isFree() { return super.isFree() && !carryingPatient; }

    @Override
    protected void onSceneCompleted() {
        AID coordinator = directory.first(Capabilities.MEDICAL_COORDINATION);
        IncidentInfo inc = lastIncidentForTransport;
        if (coordinator == null || inc == null) { returnHome(); return; }
        carryingPatient = true;
        patientIncident = inc.getId();
        RequestHospital rq = new RequestHospital();
        rq.setIncidentId(inc.getId());
        rq.setX(position.getX());
        rq.setY(position.getY());
        sendAction(ACLMessage.REQUEST, coordinator, rq, "HOSP-" + inc.getId());
        waitingExternal = true;
        externalWait = 0;
    }

    @Override
    protected void clearMission() {
        lastIncidentForTransport = incident;
        super.clearMission();
    }

    @Override
    protected boolean handleExtra(ACLMessage msg, Object content) {
        if (content instanceof HospitalAssignment && carryingPatient) {
            final HospitalAssignment ha = (HospitalAssignment) content;
            audit("HOSPITAL_ASSIGNED", ha.getIncidentId(), getLocalName() + " takes the patient to "
                    + ha.getHospital() + " at (" + ha.getX() + "," + ha.getY() + ")");
            waitingExternal = false;
            goTo(new Position(ha.getX(), ha.getY()), new Runnable() {
                @Override public void run() {
                    carryingPatient = false;
                    audit("PATIENT_DELIVERED", ha.getIncidentId(), getLocalName() + " delivered the patient to "
                            + ha.getHospital());
                    reportAvailable();
                    returnHome();
                }
            });
            return true;
        }
        if (msg.getPerformative() == ACLMessage.FAILURE && carryingPatient) {
            audit("HOSPITAL_UNAVAILABLE", patientIncident, getLocalName()
                    + " cannot place the patient (" + msg.getContent() + "); keeps searching on its own");
            onExternalTimeoutFallback();
            return true;
        }
        return false;
    }

    private void onExternalTimeoutFallback() {
        carryingPatient = false;
        waitingExternal = false;
        returnHome();
    }

    @Override
    protected void onExternalTimeout() {
        carryingPatient = false;
        returnHome();
    }
}
