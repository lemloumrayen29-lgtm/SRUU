package sruu.ontology;

import jade.content.Predicate;

/** INFORM Dispatcher -> Units: police perimeter is established, access is cleared. */
public class PerimeterSecured implements Predicate {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private boolean secured;

    public PerimeterSecured() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public boolean isSecured() { return secured; }
    public void setSecured(boolean v) { this.secured = v; }
}
