package sruu.agents;

import jade.content.AgentAction;
import jade.content.ContentElement;
import jade.content.Predicate;
import jade.content.onto.basic.Action;
import jade.core.AID;
import jade.core.Agent;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import sruu.behaviours.ProviderDirectory;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.LogEvent;
import sruu.utils.Capabilities;
import sruu.utils.Logger;

/**
 * Common services of every SRUU agent: ontology/content-language setup, DF registration,
 * subscription-based service discovery, typed ACL sending and audit trail towards the Logger agent.
 */
public abstract class BaseAgent extends Agent {
    protected final ProviderDirectory directory = new ProviderDirectory(this);

    /** Must be called first in setup(). */
    protected void initOntology() {
        getContentManager().registerLanguage(EmergencyOntology.CODEC);
        getContentManager().registerOntology(EmergencyOntology.getInstance());
    }

    protected void registerServices(String serviceName, String... types) {
        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        for (String type : types) {
            ServiceDescription sd = new ServiceDescription();
            sd.setType(type);
            sd.setName(serviceName);
            dfd.addServices(sd);
        }
        try {
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            Logger.error("DF registration failed for " + getLocalName() + ": " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ typed sending

    protected ACLMessage newMessage(int performative, AID to, String conversationId) {
        ACLMessage msg = new ACLMessage(performative);
        if (to != null) msg.addReceiver(to);
        if (conversationId != null) msg.setConversationId(conversationId);
        msg.setLanguage(FIPANames.ContentLanguage.FIPA_SL);
        msg.setOntology(EmergencyOntology.NAME);
        return msg;
    }

    /** Fills the content of a message with an ontology Predicate. */
    protected void fill(ACLMessage msg, Predicate predicate) {
        try {
            getContentManager().fillContent(msg, predicate);
        } catch (Exception e) {
            Logger.error(getLocalName() + ": cannot encode " + predicate.getClass().getSimpleName() + ": " + e);
        }
    }

    /** Fills the content of a message with an ontology AgentAction (wrapped in a FIPA Action). */
    protected void fill(ACLMessage msg, AID actor, AgentAction action) {
        try {
            getContentManager().fillContent(msg, new Action(actor, action));
        } catch (Exception e) {
            Logger.error(getLocalName() + ": cannot encode " + action.getClass().getSimpleName() + ": " + e);
        }
    }

    protected void sendPredicate(int performative, AID to, Predicate predicate, String conversationId) {
        if (to == null) return;
        ACLMessage msg = newMessage(performative, to, conversationId);
        fill(msg, predicate);
        send(msg);
    }

    protected void sendAction(int performative, AID to, AgentAction action, String conversationId) {
        if (to == null) return;
        ACLMessage msg = newMessage(performative, to, conversationId);
        fill(msg, to, action);
        send(msg);
    }

    /** Plain-text message that still carries the ontology tag (e.g. REFUSE/FAILURE reasons). */
    protected void sendText(int performative, AID to, String text, String conversationId) {
        if (to == null) return;
        ACLMessage msg = new ACLMessage(performative);
        msg.addReceiver(to);
        msg.setOntology(EmergencyOntology.NAME);
        if (conversationId != null) msg.setConversationId(conversationId);
        msg.setContent(text);
        send(msg);
    }

    /** Decodes the content: returns the Predicate, or the AgentAction inside an Action; null for plain text. */
    protected Object extract(ACLMessage msg) {
        if (msg == null || msg.getLanguage() == null) return null;
        try {
            ContentElement ce = getContentManager().extractContent(msg);
            if (ce instanceof Action) return ((Action) ce).getAction();
            return ce;
        } catch (Exception e) {
            Logger.error(getLocalName() + ": cannot decode message from "
                    + (msg.getSender() == null ? "?" : msg.getSender().getLocalName()) + ": " + e);
            return null;
        }
    }

    // ------------------------------------------------------------------ audit

    /** Prints an audit line and forwards it (ACL INFORM / LogEvent) to the passive Logger agent. */
    protected void audit(String category, String incidentId, String details) {
        long now = System.currentTimeMillis();
        Logger.info("[" + category + "] " + (incidentId == null ? "-" : incidentId) + " | " + details);
        AID logger = directory.first(Capabilities.INCIDENT_LOGGER);
        if (logger == null) return;
        LogEvent ev = new LogEvent();
        ev.setTimestamp(now);
        ev.setSource(getLocalName());
        ev.setCategory(category);
        ev.setIncidentId(incidentId == null ? "-" : incidentId);
        ev.setDetails(details == null ? "" : details);
        sendPredicate(ACLMessage.INFORM, logger, ev, "AUDIT");
    }

    @Override
    protected void takeDown() {
        try { DFService.deregister(this); } catch (FIPAException e) { /* platform shutting down */ }
    }
}
