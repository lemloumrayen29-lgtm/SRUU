package sruu.ontology;

import jade.content.AgentAction;

/** REQUEST MedicalCoordinator -> Hospital: reserve a bed. */
public class AdmitPatient implements AgentAction {
    private static final long serialVersionUID = 1L;
    private String incidentId;

    public AdmitPatient() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
}
