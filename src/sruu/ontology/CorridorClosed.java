package sruu.ontology;

import jade.content.Predicate;

/** INFORM TrafficController -> Units: corridor expired. */
public class CorridorClosed implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String unit;

    public CorridorClosed() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getUnit() { return unit; }
    public void setUnit(String v) { this.unit = v; }
}
