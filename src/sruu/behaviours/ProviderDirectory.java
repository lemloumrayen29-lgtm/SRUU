package sruu.behaviours;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jade.core.AID;
import jade.core.Agent;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.proto.SubscriptionInitiator;
import sruu.utils.Logger;

/**
 * Non-blocking "yellow pages". Instead of calling the blocking DFService.search() each time, the agent
 * SUBSCRIBES once per capability to the JADE Directory Facilitator; the DF then pushes every
 * registration / deregistration as an ACL INFORM, and this class keeps a local cache.
 * Agent names are therefore never hard-coded and no behaviour ever waits for the DF.
 */
public class ProviderDirectory {
    private final Agent agent;
    private final Map<String, Set<AID>> providers = new ConcurrentHashMap<String, Set<AID>>();

    public ProviderDirectory(Agent agent) { this.agent = agent; }

    public void subscribe(String... types) {
        for (String type : types) {
            if (providers.containsKey(type)) continue;
            providers.put(type, Collections.synchronizedSet(new LinkedHashSet<AID>()));
            DFAgentDescription template = new DFAgentDescription();
            ServiceDescription sd = new ServiceDescription();
            sd.setType(type);
            template.addServices(sd);
            ACLMessage msg = DFService.createSubscriptionMessage(agent, agent.getDefaultDF(), template, null);
            agent.addBehaviour(new Subscriber(agent, msg, type));
        }
    }

    /** Current providers of a capability (snapshot copy). */
    public List<AID> get(String type) {
        Set<AID> set = providers.get(type);
        if (set == null) return new ArrayList<AID>();
        synchronized (set) { return new ArrayList<AID>(set); }
    }

    public AID first(String type) {
        List<AID> l = get(type);
        return l.isEmpty() ? null : l.get(0);
    }

    private class Subscriber extends SubscriptionInitiator {
        private static final long serialVersionUID = 1L;
        private final String type;

        Subscriber(Agent a, ACLMessage msg, String type) { super(a, msg); this.type = type; }

        @Override
        protected void handleInform(ACLMessage inform) {
            try {
                DFAgentDescription[] dfds = DFService.decodeNotification(inform.getContent());
                Set<AID> set = providers.get(type);
                for (DFAgentDescription dfd : dfds) {
                    boolean offers = false;
                    Iterator<?> it = dfd.getAllServices();
                    while (it.hasNext()) {
                        ServiceDescription sd = (ServiceDescription) it.next();
                        if (type.equals(sd.getType())) offers = true;
                    }
                    if (offers) set.add(dfd.getName()); else set.remove(dfd.getName());
                }
            } catch (FIPAException e) {
                Logger.error("DF notification could not be decoded: " + e.getMessage());
            }
        }
    }
}
