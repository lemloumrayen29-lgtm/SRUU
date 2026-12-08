package sruu.ontology;

import jade.content.Predicate;

/** INFORM MedicalCoordinator -> Ambulance: destination hospital. */
public class HospitalAssignment implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String hospital;
    private int x;
    private int y;

    public HospitalAssignment() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getHospital() { return hospital; }
    public void setHospital(String v) { this.hospital = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
}
