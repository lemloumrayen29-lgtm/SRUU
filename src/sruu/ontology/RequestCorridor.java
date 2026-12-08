package sruu.ontology;

import jade.content.AgentAction;

/** REQUEST Dispatcher -> TrafficController: open a corridor. */
public class RequestCorridor implements AgentAction {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String unit;
    private int fromX;
    private int fromY;
    private int toX;
    private int toY;
    private long ttlMs;

    public RequestCorridor() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getUnit() { return unit; }
    public void setUnit(String v) { this.unit = v; }
    public int getFromX() { return fromX; }
    public void setFromX(int v) { this.fromX = v; }
    public int getFromY() { return fromY; }
    public void setFromY(int v) { this.fromY = v; }
    public int getToX() { return toX; }
    public void setToX(int v) { this.toX = v; }
    public int getToY() { return toY; }
    public void setToY(int v) { this.toY = v; }
    public long getTtlMs() { return ttlMs; }
    public void setTtlMs(long v) { this.ttlMs = v; }
}
