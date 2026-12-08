package sruu.agents;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Vector;

import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.proto.ContractNetInitiator;
import sruu.decision.UtilityFunction;
import sruu.ontology.Alert;
import sruu.ontology.CorridorOpen;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.IncidentInfo;
import sruu.ontology.MissionReport;
import sruu.ontology.Offer;
import sruu.ontology.PerimeterSecured;
import sruu.ontology.Release;
import sruu.ontology.RequestCorridor;
import sruu.ontology.Respond;
import sruu.ontology.Saturation;
import sruu.utils.Capabilities;
import sruu.utils.Config;
import sruu.utils.Logger;

/**
 * Dispatcher: heart of the system.
 * <ul>
 *  <li>receives INFORM(Alert) from sensors and splits each incident into "slots" (one per needed capability);</li>
 *  <li>runs one FIPA Contract Net per slot (CFP / PROPOSE / ACCEPT / REJECT), providers found through the DF;</li>
 *  <li>ranks offers with {@link UtilityFunction}; unit coordinates come ONLY from the PROPOSE messages;</li>
 *  <li>tracks every slot until resolution; re-assigns when a unit aborts, is pre-empted, fails, or when a
 *      clearly better unit becomes free;</li>
 *  <li>retries unserved slots on a ticker (never busy-waits) and gives up after a bounded time (no deadlock).</li>
 * </ul>
 */
public class DispatcherAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;

    enum SlotState { PENDING, NEGOTIATING, ASSIGNED, ON_SCENE, DONE, FAILED }

    static class IncidentRec {
        String id, type;
        int severity, x, y;
        long detectedAt, firstArrival, resolvedAt;
        boolean cleared, secured, closed, perimeterRequired;
        final List<SlotRec> slots = new ArrayList<SlotRec>();
    }

    static class SlotRec {
        String id, capability, unitName;
        IncidentRec inc;
        boolean primary, needsClearance, rebidding;
        SlotState state = SlotState.PENDING;
        AID unit;
        double utility;
        int attempts, rebids, remaining, unitX, unitY;
        long createdAt, nextTry, assignedAt;
    }

    private final Map<String, IncidentRec> incidents = new LinkedHashMap<String, IncidentRec>();
    private final Map<String, SlotRec> slots = new HashMap<String, SlotRec>();
    /** unit local name -> slot it is committed to (guards against double booking between parallel CNPs). */
    private final Map<String, SlotRec> assignedUnits = new HashMap<String, SlotRec>();
    private int slotSeq = 0;

    @Override
    protected void setup() {
        initOntology();
        registerServices("Urban Emergency Dispatcher", Capabilities.DISPATCHER);
        directory.subscribe(Capabilities.DISPATCH_CAPABILITIES);
        directory.subscribe(Capabilities.TRAFFIC_CONTROL, Capabilities.INCIDENT_LOGGER);
        Logger.info("Dispatcher ready: " + getLocalName());

        final MessageTemplate inboxTemplate = MessageTemplate.and(
                MessageTemplate.MatchOntology(EmergencyOntology.NAME),
                MessageTemplate.not(MessageTemplate.MatchProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET)));

        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(inboxTemplate);
                if (msg == null) { block(); return; }
                Object content = extract(msg);
                if (content instanceof Alert) onAlert((Alert) content, msg);
                else if (content instanceof MissionReport) onReport((MissionReport) content, msg);
                else if (content instanceof Saturation) {
                    audit("SATURATION_NOTED", null, "MedicalCoordinator reports: " + ((Saturation) content).getDetail());
                } else if (content instanceof CorridorOpen) {
                    CorridorOpen c = (CorridorOpen) content;
                    audit("CORRIDOR_OPEN", c.getIncidentId(), "corridor confirmed for unit " + c.getUnit());
                }
            }
        });

        addBehaviour(new TickerBehaviour(this, Config.RETRY_MS) {
            private static final long serialVersionUID = 1L;
            @Override
            protected void onTick() { retryPending(); }
        });
    }

    // ------------------------------------------------------------------ incident intake

    private void onAlert(Alert alert, ACLMessage msg) {
        IncidentInfo info = alert.getIncident();
        if (info == null || info.getId() == null || incidents.containsKey(info.getId())) return;
        String type = info.getType();
        if (!("FIRE".equals(type) || "MEDICAL".equals(type) || "STRUCTURAL_COLLAPSE".equals(type)
                || "BIOHAZARD".equals(type) || "CRYOGENIC_LEAK".equals(type))) {
            audit("INCIDENT_REJECTED", info.getId(), "unknown incident type " + type);
            return;
        }
        IncidentRec inc = new IncidentRec();
        inc.id = info.getId();
        inc.type = type;
        inc.severity = Math.max(1, Math.min(5, info.getSeverity()));
        inc.x = info.getX();
        inc.y = info.getY();
        inc.detectedAt = info.getDetectedAt() > 0 ? info.getDetectedAt() : System.currentTimeMillis();
        incidents.put(inc.id, inc);
        plan(inc);

        StringBuilder planText = new StringBuilder();
        for (SlotRec s : inc.slots) planText.append(planText.length() == 0 ? "" : ",").append(s.capability);
        audit("INCIDENT_DETECTED", inc.id, String.format(Locale.ROOT, "type=%s sev=%d at=(%d,%d) sensor=%s plan=%s",
                inc.type, inc.severity, inc.x, inc.y, msg.getSender().getLocalName(), planText));

        for (SlotRec s : new ArrayList<SlotRec>(inc.slots)) allocate(s, false);
    }

    /** Response plan: which capabilities does each kind of incident require? */
    private void plan(IncidentRec inc) {
        if ("FIRE".equals(inc.type)) {
            addSlot(inc, Capabilities.FIRE, true);
            if (inc.severity >= 3) addSlot(inc, Capabilities.PERIMETER, false);
            if (inc.severity >= 4) addSlot(inc, Capabilities.CROWD_CONTROL, false);
        } else if ("MEDICAL".equals(inc.type)) {
            addSlot(inc, Capabilities.MEDICAL, true);
        } else if ("STRUCTURAL_COLLAPSE".equals(inc.type)) {
            inc.perimeterRequired = true;
            addSlot(inc, Capabilities.PERIMETER, false);
            addSlot(inc, Capabilities.RESCUE, true);
            addSlot(inc, Capabilities.MEDICAL, true);
        } else {   // BIOHAZARD, CRYOGENIC_LEAK
            inc.perimeterRequired = true;
            addSlot(inc, Capabilities.BIOHAZARD_CONTAINMENT, true);
            addSlot(inc, Capabilities.PERIMETER, false);
            if (inc.severity >= 4) addSlot(inc, Capabilities.MEDICAL, false);
        }
    }

    private void addSlot(IncidentRec inc, String capability, boolean primary) {
        SlotRec s = new SlotRec();
        s.id = "S" + (++slotSeq);
        s.inc = inc;
        s.capability = capability;
        s.primary = primary;
        s.needsClearance = inc.perimeterRequired && !Capabilities.PERIMETER.equals(capability)
                && !Capabilities.CROWD_CONTROL.equals(capability);
        s.createdAt = System.currentTimeMillis();
        inc.slots.add(s);
        slots.put(s.id, s);
    }

    // ------------------------------------------------------------------ FIPA Contract Net

    private Respond buildRespond(SlotRec slot) {
        IncidentInfo info = new IncidentInfo();
        info.setId(slot.inc.id);
        info.setType(slot.inc.type);
        info.setSeverity(slot.inc.severity);
        info.setX(slot.inc.x);
        info.setY(slot.inc.y);
        info.setDetectedAt(slot.inc.detectedAt);
        Respond r = new Respond();
        r.setIncident(info);
        r.setCapability(slot.capability);
        r.setSlotId(slot.id);
        r.setNeedsClearance(slot.needsClearance);
        r.setWork(slot.remaining);
        return r;
    }

    private void allocate(final SlotRec slot, final boolean rebid) {
        if (slot.inc.closed) return;
        if (!rebid && slot.state == SlotState.NEGOTIATING) return;
        List<AID> providers = directory.get(slot.capability);
        if (rebid && slot.unit != null) providers.remove(slot.unit);
        if (providers.isEmpty()) {
            if (!rebid) setPending(slot, "NO_PROVIDER registered for " + slot.capability);
            return;
        }
        if (rebid) slot.rebidding = true; else slot.state = SlotState.NEGOTIATING;
        slot.attempts++;

        ACLMessage cfp = newMessage(ACLMessage.CFP, null, "CNP-" + slot.id + "-" + slot.attempts + (rebid ? "R" : ""));
        for (AID p : providers) cfp.addReceiver(p);
        cfp.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
        cfp.setReplyByDate(new Date(System.currentTimeMillis() + Config.CFP_TIMEOUT_MS));
        fill(cfp, providers.get(0), buildRespond(slot));
        audit("CFP", slot.inc.id, "slot=" + slot.id + " capability=" + slot.capability
                + " providers=" + providers.size() + (rebid ? " (re-bid)" : "") + " attempt=" + slot.attempts);

        addBehaviour(new ContractNetInitiator(this, cfp) {
            private static final long serialVersionUID = 1L;

            @SuppressWarnings({ "rawtypes", "unchecked" })
            @Override
            protected void handleAllResponses(Vector responses, Vector acceptances) {
                evaluate(slot, rebid, responses, acceptances);
            }

            @Override
            protected void handleFailure(ACLMessage failure) {
                String who = failure.getSender() == null ? "?" : failure.getSender().getLocalName();
                if (slot.unitName != null && slot.unitName.equals(who)
                        && (slot.state == SlotState.ASSIGNED)) {
                    assignedUnits.remove(who);
                    slot.unit = null;
                    slot.unitName = null;
                    audit("ASSIGN_FAILED", slot.inc.id, "unit " + who + " could not honour the contract: "
                            + failure.getContent());
                    setPending(slot, null);
                    slot.nextTry = 0;
                    retryPending();
                }
            }
        });
    }

    private void evaluate(SlotRec slot, boolean rebid, Vector<?> responses, Vector<ACLMessage> acceptances) {
        IncidentRec inc = slot.inc;
        List<ACLMessage> proposals = new ArrayList<ACLMessage>();
        ACLMessage best = null;
        Offer bestOffer = null;
        SlotRec bestHolder = null;
        boolean bestPreempt = false;
        double bestU = -1;

        for (Object o : responses) {
            ACLMessage r = (ACLMessage) o;
            if (r.getPerformative() != ACLMessage.PROPOSE) continue;
            Object c = extract(r);
            if (!(c instanceof Offer)) continue;
            Offer offer = (Offer) c;
            proposals.add(r);

            String unit = r.getSender().getLocalName();
            SlotRec holder = assignedUnits.get(unit);
            boolean preempt = false, valid = true;
            if (holder != null && holder != slot) {
                boolean holderRunning = holder.state == SlotState.ASSIGNED || holder.state == SlotState.ON_SCENE;
                boolean oldEnough = System.currentTimeMillis() - holder.assignedAt >= Config.PREEMPT_MIN_AGE_MS;
                if (holderRunning && oldEnough && inc.severity >= holder.inc.severity + Config.PREEMPT_SEVERITY_GAP) preempt = true;
                else valid = false;
            } else if ("BUSY".equals(offer.getStatus()) && holder == null) {
                valid = false;
            }
            double u = UtilityFunction.score(inc.type, inc.severity, offer, preempt);
            audit("PROPOSAL", inc.id, String.format(Locale.ROOT,
                    "slot=%s unit=%s status=%s at=(%d,%d) dist=%d eta=%.1f load=%.2f res=%.2f U=%.3f%s%s",
                    slot.id, unit, offer.getStatus(), offer.getX(), offer.getY(), offer.getDistance(),
                    offer.getEta(), offer.getWorkload(), offer.getResource(), u,
                    preempt ? " [pre-emption]" : "", valid ? "" : " [invalid: unit committed elsewhere]"));
            if (valid && u > bestU) {
                best = r; bestOffer = offer; bestU = u; bestPreempt = preempt; bestHolder = holder;
            }
        }

        if (rebid && best != null && bestU < slot.utility + Config.REASSIGN_MARGIN) {
            best = null;   // not clearly better than the current unit: keep the current one
        }
        if (inc.closed) best = null;   // incident closed while negotiating (e.g. support slot no longer useful)

        for (ACLMessage r : proposals) {
            ACLMessage reply = r.createReply();
            if (r == best) {
                reply.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
                fill(reply, r.getSender(), buildRespond(slot));
            } else {
                reply.setPerformative(ACLMessage.REJECT_PROPOSAL);
                reply.setContent("NOT_SELECTED");
            }
            acceptances.add(reply);
        }
        if (!proposals.isEmpty()) {
            audit("CNP_RESULT", inc.id, "slot=" + slot.id + " proposals=" + proposals.size()
                    + " winner=" + (best == null ? "none" : best.getSender().getLocalName())
                    + " rejected=" + (proposals.size() - (best == null ? 0 : 1)));
        }

        if (best == null) {
            if (rebid) slot.rebidding = false;
            else if (!inc.closed) setPending(slot, proposals.isEmpty() ? "no unit available" : "no valid offer");
            return;
        }

        String unitName = best.getSender().getLocalName();
        SlotRec preempted = null;
        if (bestPreempt && bestHolder != null) {
            preempted = bestHolder;
            assignedUnits.remove(unitName);
            preempted.unit = null;
            preempted.unitName = null;
            preempted.state = SlotState.PENDING;
            preempted.nextTry = 0;
            audit("PREEMPT", preempted.inc.id, "unit " + unitName + " taken away from slot " + preempted.id
                    + " (sev " + preempted.inc.severity + ") for " + inc.id + " (sev " + inc.severity + ")");
        }
        if (rebid && slot.unit != null) {
            Release rel = new Release();
            rel.setIncidentId(inc.id);
            rel.setSlotId(slot.id);
            sendAction(ACLMessage.REQUEST, slot.unit, rel, "RELEASE-" + slot.id);
            assignedUnits.remove(slot.unitName);
            audit("REASSIGN", inc.id, String.format(Locale.ROOT,
                    "slot=%s: %s replaced by better unit %s (U %.3f -> %.3f)",
                    slot.id, slot.unitName, unitName, slot.utility, bestU));
        }
        slot.unit = best.getSender();
        slot.unitName = unitName;
        slot.utility = bestU;
        slot.state = SlotState.ASSIGNED;
        slot.assignedAt = System.currentTimeMillis();
        slot.unitX = bestOffer.getX();
        slot.unitY = bestOffer.getY();
        slot.rebidding = false;
        assignedUnits.put(unitName, slot);
        audit("ASSIGNED", inc.id, String.format(Locale.ROOT,
                "unit=%s slot=%s capability=%s U=%.3f eta=%.1f ticks", unitName, slot.id, slot.capability,
                bestU, bestOffer.getEta()));
        requestCorridor(slot);

        if (preempted != null) {
            audit("REASSIGN", preempted.inc.id, "slot " + preempted.id + " (" + preempted.capability
                    + ") goes back to negotiation after pre-emption");
            allocate(preempted, false);
        }
    }

    private void setPending(SlotRec slot, String reason) {
        slot.state = SlotState.PENDING;
        slot.nextTry = System.currentTimeMillis() + Config.RETRY_MS;
        if (reason != null && (slot.attempts <= 1 || slot.attempts % 5 == 0)) {
            audit("NO_UNIT", slot.inc.id, "slot=" + slot.id + " capability=" + slot.capability
                    + ": " + reason + " -> queued, retry every " + Config.RETRY_MS + " ms (attempt " + slot.attempts + ")");
        }
    }

    /** Called by the ticker and whenever a unit becomes free. Never blocks. */
    private void retryPending() {
        long now = System.currentTimeMillis();
        for (IncidentRec inc : new ArrayList<IncidentRec>(incidents.values())) {
            if (inc.closed) continue;
            for (SlotRec s : new ArrayList<SlotRec>(inc.slots)) {
                if (s.state != SlotState.PENDING || now < s.nextTry) continue;
                long limit = s.primary ? Config.PRIMARY_MAX_WAIT_MS : Config.SUPPORT_MAX_WAIT_MS;
                if (now - s.createdAt > limit) fail(s, "no unit found within " + (limit / 1000) + " s");
                else allocate(s, false);
            }
        }
    }

    private void fail(SlotRec slot, String why) {
        slot.state = SlotState.FAILED;
        audit("SLOT_FAILED", slot.inc.id, "slot=" + slot.id + " capability=" + slot.capability + ": " + why);
        if (Capabilities.PERIMETER.equals(slot.capability) && !slot.inc.cleared) {
            slot.inc.cleared = true;
            slot.inc.secured = false;
            broadcastClearance(slot.inc, false);   // deadlock guard: do not make units wait for a perimeter that will never come
        }
        checkClosure(slot.inc);
    }

    // ------------------------------------------------------------------ reports from units

    private void onReport(MissionReport r, ACLMessage msg) {
        String event = r.getEvent();
        String sender = msg.getSender().getLocalName();
        SlotRec slot = slots.get(r.getSlotId());

        if ("AVAILABLE".equals(event) || "RELEASED".equals(event)) {
            if ("RELEASED".equals(event)) audit("RELEASED", r.getIncidentId(), "unit " + sender + " released the slot");
            onUnitFreed();
            return;
        }
        if (slot == null || "ACCEPTED".equals(event)) return;
        IncidentRec inc = slot.inc;
        boolean current = sender.equals(slot.unitName);

        if ("ARRIVED".equals(event)) {
            if (!current) return;
            slot.state = SlotState.ON_SCENE;
            if (inc.firstArrival == 0) {
                inc.firstArrival = r.getTimestamp() > 0 ? r.getTimestamp() : System.currentTimeMillis();
                audit("FIRST_ARRIVAL", inc.id, String.format(Locale.ROOT, "unit=%s response time=%.1f s",
                        sender, (inc.firstArrival - inc.detectedAt) / 1000.0));
            }
            if (Capabilities.PERIMETER.equals(slot.capability)) {
                inc.cleared = true;
                inc.secured = true;
                audit("PERIMETER_SECURED", inc.id, "police " + sender + " secured the perimeter; units are cleared to enter");
                broadcastClearance(inc, true);
            } else if (inc.cleared && slot.needsClearance) {
                PerimeterSecured ps = new PerimeterSecured();
                ps.setIncidentId(inc.id);
                ps.setSecured(inc.secured);
                sendPredicate(ACLMessage.INFORM, slot.unit, ps, "CLEAR-" + inc.id);
            }
        } else if ("COMPLETED".equals(event)) {
            if (!current) return;
            slot.state = SlotState.DONE;
            if (assignedUnits.get(sender) == slot) assignedUnits.remove(sender);
            audit("COMPLETED", inc.id, "unit=" + sender + " finished slot=" + slot.id + " (" + slot.capability + ")");
            checkClosure(inc);
            onUnitFreed();
        } else if ("ABORT".equals(event)) {
            slot.remaining = Math.max(slot.remaining, r.getRemaining());
            if (!current) {   // pre-empted / already re-assigned: the dispatcher already knows
                audit("ABORT", inc.id, "unit=" + sender + " abandoned slot=" + slot.id + " (" + r.getDetail() + ")");
                return;
            }
            if (assignedUnits.get(sender) == slot) assignedUnits.remove(sender);
            slot.unit = null;
            slot.unitName = null;
            audit("ABORT", inc.id, "unit=" + sender + " abandoned slot=" + slot.id + ": " + r.getDetail()
                    + " (work remaining=" + r.getRemaining() + ")");
            audit("REASSIGN", inc.id, "slot " + slot.id + " (" + slot.capability + ") re-opened after abort");
            slot.state = SlotState.PENDING;
            slot.nextTry = 0;
            allocate(slot, false);
            onUnitFreed();
        }
    }

    /** A unit became free: serve queued slots at once and look for clearly better units for running assignments. */
    private void onUnitFreed() {
        for (IncidentRec inc : new ArrayList<IncidentRec>(incidents.values())) {
            if (inc.closed) continue;
            for (SlotRec s : new ArrayList<SlotRec>(inc.slots)) {
                if (s.state == SlotState.PENDING) s.nextTry = 0;
            }
        }
        retryPending();
        long now = System.currentTimeMillis();
        for (IncidentRec inc : new ArrayList<IncidentRec>(incidents.values())) {
            if (inc.closed) continue;
            for (SlotRec s : new ArrayList<SlotRec>(inc.slots)) {
                if (s.state == SlotState.ASSIGNED && !s.rebidding && s.rebids < 2 && now - s.assignedAt > 1000) {
                    s.rebids++;
                    allocate(s, true);
                }
            }
        }
    }

    private void broadcastClearance(IncidentRec inc, boolean secured) {
        for (SlotRec s : inc.slots) {
            if (s.unit != null && s.needsClearance
                    && (s.state == SlotState.ASSIGNED || s.state == SlotState.ON_SCENE)) {
                PerimeterSecured ps = new PerimeterSecured();
                ps.setIncidentId(inc.id);
                ps.setSecured(secured);
                sendPredicate(ACLMessage.INFORM, s.unit, ps, "CLEAR-" + inc.id);
            }
        }
    }

    private void requestCorridor(SlotRec slot) {
        AID traffic = directory.first(Capabilities.TRAFFIC_CONTROL);
        if (traffic == null) return;
        RequestCorridor rc = new RequestCorridor();
        rc.setIncidentId(slot.inc.id);
        rc.setUnit(slot.unitName);
        rc.setFromX(slot.unitX);
        rc.setFromY(slot.unitY);
        rc.setToX(slot.inc.x);
        rc.setToY(slot.inc.y);
        rc.setTtlMs(Config.CORRIDOR_TTL_MS);
        sendAction(ACLMessage.REQUEST, traffic, rc, "CORRIDOR-" + slot.id);
    }

    private void checkClosure(IncidentRec inc) {
        if (inc.closed) return;
        boolean primaryFailed = false, primariesDone = true, allDone = true;
        for (SlotRec s : inc.slots) {
            if (s.primary && s.state == SlotState.FAILED) primaryFailed = true;
            if (s.primary && s.state != SlotState.DONE) primariesDone = false;
        }
        if (primariesDone && !primaryFailed) {   // support slots never served are no longer useful
            for (SlotRec s : inc.slots) {
                if (!s.primary && (s.state == SlotState.PENDING || s.state == SlotState.NEGOTIATING)) {
                    s.state = SlotState.FAILED;
                    audit("SLOT_CANCELLED", inc.id, "slot=" + s.id + " capability=" + s.capability
                            + " cancelled: primary work already completed");
                }
            }
        }
        for (SlotRec s : inc.slots) {
            if (s.state != SlotState.DONE && s.state != SlotState.FAILED) allDone = false;
        }
        if (primaryFailed) {
            inc.closed = true;
            for (SlotRec s : inc.slots) {
                if (s.state == SlotState.PENDING || s.state == SlotState.NEGOTIATING) s.state = SlotState.FAILED;
            }
            audit("INCIDENT_UNRESOLVED", inc.id, "no unit could be assigned to a mandatory capability");
        } else if (allDone) {
            inc.closed = true;
            inc.resolvedAt = System.currentTimeMillis();
            audit("INCIDENT_RESOLVED", inc.id, String.format(Locale.ROOT, "resolution time=%.1f s",
                    (inc.resolvedAt - inc.detectedAt) / 1000.0));
        }
    }
}
