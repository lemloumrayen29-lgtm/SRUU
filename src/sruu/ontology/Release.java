package sruu.ontology;

import jade.content.AgentAction;

/** REQUEST Dispatcher -> Unit: abandon the slot (a better unit was found). */
public class Release implements AgentAction {
    private static final long serialVersionUID = 1L;
    private String incidentId;
    private String slotId;

    public Release() {}

    public String getIncidentId() { return incidentId; }
    public void setIncidentId(String v) { this.incidentId = v; }
    public String getSlotId() { return slotId; }
    public void setSlotId(String v) { this.slotId = v; }
}
