package sruu.ontology;

import jade.content.AgentAction;

/** CFP / ACCEPT_PROPOSAL content: respond to an incident with a given capability. */
public class Respond implements AgentAction {
    private static final long serialVersionUID = 1L;
    private IncidentInfo incident;
    private String capability;
    private String slotId;
    private boolean needsClearance;
    private int work;

    public Respond() {}

    public IncidentInfo getIncident() { return incident; }
    public void setIncident(IncidentInfo v) { this.incident = v; }
    public String getCapability() { return capability; }
    public void setCapability(String v) { this.capability = v; }
    public String getSlotId() { return slotId; }
    public void setSlotId(String v) { this.slotId = v; }
    public boolean isNeedsClearance() { return needsClearance; }
    public void setNeedsClearance(boolean v) { this.needsClearance = v; }
    public int getWork() { return work; }
    public void setWork(int v) { this.work = v; }
}
