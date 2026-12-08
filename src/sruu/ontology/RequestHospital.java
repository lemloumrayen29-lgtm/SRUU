package sruu.ontology;

import jade.content.AgentAction;

/** REQUEST Ambulance -> MedicalCoordinator: where do I take the patient? */
public class RequestHospital implements AgentAction {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private int x;
    private int y;

    public RequestHospital() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
}
