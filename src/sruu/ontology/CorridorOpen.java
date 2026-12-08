package sruu.ontology;

import jade.content.Predicate;

/** INFORM TrafficController -> Units: emergency corridor with expiry timeout. */
public class CorridorOpen implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String unit;
    private long expiresAt;

    public CorridorOpen() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getUnit() { return unit; }
    public void setUnit(String v) { this.unit = v; }
    public long getExpiresAt() { return expiresAt; }
    public void setExpiresAt(long v) { this.expiresAt = v; }
}
