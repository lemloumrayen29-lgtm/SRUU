package sruu.ontology;

import jade.content.Predicate;

/** INFORM Any agent -> Logger: audit record. */
public class LogEvent implements Predicate {
    private static final long serialVersionUID = 1L;
    private long timestamp;
    private String source;
    private String category;
    private String incidentId;
    private String details;

    public LogEvent() {}

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long v) { this.timestamp = v; }
    public String getSource() { return source; }
    public void setSource(String v) { this.source = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getDetails() { return details; }
    public void setDetails(String v) { this.details = v; }
}
