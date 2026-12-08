package sruu.ontology;

import jade.content.Concept;

/** Incident description (type, severity, fixed sensor coordinates). */
public class IncidentInfo implements Concept {
    private static final long serialVersionUID = 1L;
    private String id;
    private String type;
    private int severity;
    private int x;
    private int y;
    private long detectedAt;

    public IncidentInfo() {}

    public String getId() { return id; }
    public void setId(String v) { this.id = v; }
    public String getType() { return type; }
    public void setType(String v) { this.type = v; }
    public int getSeverity() { return severity; }
    public void setSeverity(int v) { this.severity = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
    public long getDetectedAt() { return detectedAt; }
    public void setDetectedAt(long v) { this.detectedAt = v; }
}
