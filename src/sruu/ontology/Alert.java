package sruu.ontology;

import jade.content.Predicate;

/** INFORM Sensor -> Dispatcher: a new incident was detected. */
public class Alert implements Predicate {
    private static final long serialVersionUID = 1L;
    private IncidentInfo incident;

    public Alert() {}

    public IncidentInfo getIncident() { return incident; }
    public void setIncident(IncidentInfo v) { this.incident = v; }
}
