package sruu.ontology;

import jade.content.Predicate;

/** INFORM Unit -> Dispatcher: ACCEPTED, ARRIVED, COMPLETED, ABORT, RELEASED, AVAILABLE. */
public class MissionReport implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String slotId;
    private String unit;
    private String event;
    private String detail;
    private int x;
    private int y;
    private int remaining;
    private long timestamp;

    public MissionReport() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getSlotId() { return slotId; }
    public void setSlotId(String v) { this.slotId = v; }
    public String getUnit() { return unit; }
    public void setUnit(String v) { this.unit = v; }
    public String getEvent() { return event; }
    public void setEvent(String v) { this.event = v; }
    public String getDetail() { return detail; }
    public void setDetail(String v) { this.detail = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
    public int getRemaining() { return remaining; }
    public void setRemaining(int v) { this.remaining = v; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long v) { this.timestamp = v; }
}
