package sruu.ontology;

import jade.content.Predicate;

/** PROPOSE Unit -> Dispatcher: unit state, coordinates and cost factors. */
public class Offer implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String slotId;
    private String unitKind;
    private String status;
    private int x;
    private int y;
    private int distance;
    private double eta;
    private double workload;
    private double resource;
    private int currentSeverity;

    public Offer() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getSlotId() { return slotId; }
    public void setSlotId(String v) { this.slotId = v; }
    public String getUnitKind() { return unitKind; }
    public void setUnitKind(String v) { this.unitKind = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
    public int getDistance() { return distance; }
    public void setDistance(int v) { this.distance = v; }
    public double getEta() { return eta; }
    public void setEta(double v) { this.eta = v; }
    public double getWorkload() { return workload; }
    public void setWorkload(double v) { this.workload = v; }
    public double getResource() { return resource; }
    public void setResource(double v) { this.resource = v; }
    public int getCurrentSeverity() { return currentSeverity; }
    public void setCurrentSeverity(int v) { this.currentSeverity = v; }
}
