package sruu.agents;

import java.util.LinkedList;
import java.util.Locale;

import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.proto.ContractNetResponder;
import sruu.environment.CityMap;
import sruu.environment.MovementManager;
import sruu.model.Position;
import sruu.ontology.CorridorOpen;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.IncidentInfo;
import sruu.ontology.MissionReport;
import sruu.ontology.Offer;
import sruu.ontology.PerimeterSecured;
import sruu.ontology.Release;
import sruu.ontology.Respond;
import sruu.utils.Capabilities;
import sruu.utils.Config;
import sruu.utils.Logger;

/**
 * Field unit with a finite state machine:
 * <pre>
 *   IDLE --(ACCEPT_PROPOSAL)--> EN_ROUTE --(arrival)--> ON_SCENE --(work done)--> RETURNING --(home)--> IDLE
 *                                   ^------ pre-emption / release ------+              |
 *                                   ON_SCENE --(resource exhausted: INFORM ABORT)------+
 * </pre>
 * All motion is incremental: a single TickerBehaviour advances the unit one cell per tick
 * (two cells while an emergency corridor is active). Its (x,y) position is private to the agent
 * and only travels inside ACL messages (PROPOSE / MissionReport).
 */
public abstract class EmergencyUnitAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;

    protected enum State { IDLE, EN_ROUTE, ON_SCENE, RETURNING }

    protected State state = State.IDLE;
    protected Position position;
    protected Position home;
    protected final LinkedList<Position> path = new LinkedList<Position>();
    protected Runnable onPathEnd;

    // current mission
    protected IncidentInfo incident;
    protected String slotId;
    protected int workRemaining;
    protected boolean needsClearance, cleared;
    protected int clearanceWait;
    protected boolean waitingExternal;
    protected int externalWait;

    protected double resource = 1.0;
    protected int missionsDone = 0;
    private long corridorUntil = 0;
    private String corridorIncident;
    private int moveCounter = 0;

    private final MovementManager movement = new MovementManager(CityMap.getDefault());

    // ---- to be provided by the concrete units
    protected abstract String unitKind();
    protected abstract String[] capabilities();
    protected abstract String serviceName();

    // ---- hooks with sensible defaults
    protected int workDuration(IncidentInfo inc) { return 6 + 3 * inc.getSeverity(); }
    /** Consumes resources for one tick of on-scene work; returns true if the unit is exhausted. */
    protected boolean consumeResource() { return false; }
    protected boolean isFree() { return state == State.IDLE || state == State.RETURNING; }
    protected void onIdleTick() { }
    protected void onSceneCompleted() { returnHome(); }
    protected boolean handleExtra(ACLMessage msg, Object content) { return false; }
    protected String[] extraSubscriptions() { return new String[0]; }

    @Override
    protected void setup() {
        Object[] args = getArguments();
        int x = args != null && args.length > 0 ? parseInt(args[0], 1) : 1;
        int y = args != null && args.length > 1 ? parseInt(args[1], 1) : 1;
        position = new Position(x, y);
        home = new Position(x, y);
        long enterServiceAfter = args != null && args.length > 2 ? parseInt(args[2], 0) : 0;
        initOntology();
        if (enterServiceAfter <= 0) {
            registerServices(serviceName(), capabilities());
        } else {   // demo option: the unit joins the DF later (a "new unit becomes available" event)
            addBehaviour(new WakerBehaviour(this, enterServiceAfter) {
                private static final long serialVersionUID = 1L;
                @Override
                protected void onWake() {
                    registerServices(serviceName(), capabilities());
                    Logger.info(getLocalName() + " (" + unitKind() + ") enters service now at " + position);
                }
            });
        }
        directory.subscribe(Capabilities.DISPATCHER, Capabilities.INCIDENT_LOGGER);
        directory.subscribe(extraSubscriptions());
        Logger.info(getLocalName() + " (" + unitKind() + ") ready at " + position + ", capabilities: "
                + String.join(",", capabilities()) + (enterServiceAfter > 0 ? " (enters service in " + enterServiceAfter + " ms)" : ""));

        // FIPA Contract Net participant
        MessageTemplate cfpTemplate = MessageTemplate.and(
                MessageTemplate.MatchProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET),
                MessageTemplate.MatchPerformative(ACLMessage.CFP));
        addBehaviour(new ContractNetResponder(this, cfpTemplate) {
            private static final long serialVersionUID = 1L;
            @Override
            protected ACLMessage handleCfp(ACLMessage cfp) { return onCfp(cfp); }
            @Override
            protected ACLMessage handleAcceptProposal(ACLMessage cfp, ACLMessage propose, ACLMessage accept) {
                return onAccept(cfp, accept);
            }
            @Override
            protected void handleRejectProposal(ACLMessage cfp, ACLMessage propose, ACLMessage reject) {
                // proposal not selected: nothing to undo, the unit never reserved itself
            }
        });

        // other ACL traffic (clearance, corridor, release, extras of subclasses)
        final MessageTemplate inbox = MessageTemplate.and(
                MessageTemplate.MatchOntology(EmergencyOntology.NAME),
                MessageTemplate.not(MessageTemplate.MatchProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET)));
        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(inbox);
                if (msg == null) { block(); return; }
                onMessage(msg);
            }
        });

        // incremental motion + FSM: the only place where the position changes
        addBehaviour(new TickerBehaviour(this, Config.TICK_MS) {
            private static final long serialVersionUID = 1L;
            @Override
            protected void onTick() { step(); }
        });
    }

    // ------------------------------------------------------------------ Contract Net participant

    private ACLMessage onCfp(ACLMessage cfp) {
        Object c = extract(cfp);
        if (!(c instanceof Respond)) return refuse(cfp, "NOT_UNDERSTOOD");
        IncidentInfo inc = ((Respond) c).getIncident();
        Position target = new Position(inc.getX(), inc.getY());

        String status;
        int currentSeverity = 0;
        if (isFree() && resource >= 0.3) {
            status = state == State.RETURNING ? "RETURNING" : "IDLE";
        } else if ((state == State.EN_ROUTE || state == State.ON_SCENE) && incident != null
                && inc.getSeverity() >= incident.getSeverity() + Config.PREEMPT_SEVERITY_GAP) {
            status = "BUSY";
            currentSeverity = incident.getSeverity();
        } else {
            return refuse(cfp, "BUSY");
        }
        LinkedList<Position> route = new LinkedList<Position>(movement.calculatePath(position, target));
        if (route.isEmpty() && !position.equals(target)) return refuse(cfp, "NO_PATH");

        Offer offer = new Offer();
        offer.setIncidentId(inc.getId());
        offer.setSlotId(((Respond) c).getSlotId());
        offer.setUnitKind(unitKind());
        offer.setStatus(status);
        offer.setX(position.getX());
        offer.setY(position.getY());
        offer.setDistance(position.manhattanDistanceTo(target));
        offer.setEta(route.size());
        offer.setWorkload(Math.min(1.0, missionsDone / 6.0) * 0.5 + ("BUSY".equals(status) ? 0.5 : 0.0));
        offer.setResource(resource);
        offer.setCurrentSeverity(currentSeverity);

        ACLMessage propose = cfp.createReply();
        propose.setPerformative(ACLMessage.PROPOSE);
        fill(propose, offer);
        return propose;
    }

    private ACLMessage refuse(ACLMessage cfp, String reason) {
        ACLMessage r = cfp.createReply();
        r.setPerformative(ACLMessage.REFUSE);
        r.setLanguage(null);
        r.setContent(reason);
        return r;
    }

    private ACLMessage onAccept(ACLMessage cfp, ACLMessage accept) {
        Object c = extract(accept);
        if (!(c instanceof Respond)) c = extract(cfp);
        ACLMessage reply = accept.createReply();
        if (!(c instanceof Respond)) {
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setLanguage(null);
            reply.setContent("NOT_UNDERSTOOD");
            return reply;
        }
        Respond rq = (Respond) c;
        IncidentInfo inc = rq.getIncident();
        boolean mayPreempt = (state == State.EN_ROUTE || state == State.ON_SCENE) && incident != null
                && inc.getSeverity() >= incident.getSeverity() + Config.PREEMPT_SEVERITY_GAP;
        if (!(isFree() && resource >= 0.3) && !mayPreempt) {
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setLanguage(null);
            reply.setContent("UNIT_BECAME_BUSY");
            return reply;
        }
        LinkedList<Position> route = new LinkedList<Position>(
                movement.calculatePath(position, new Position(inc.getX(), inc.getY())));
        if (route.isEmpty() && !position.equals(new Position(inc.getX(), inc.getY()))) {
            reply.setPerformative(ACLMessage.FAILURE);
            reply.setLanguage(null);
            reply.setContent("NO_PATH");
            return reply;
        }
        if (state == State.EN_ROUTE || state == State.ON_SCENE) {
            reportMission("ABORT", "PREEMPTED by " + inc.getId(), workRemaining);   // old mission, old incident
        }
        // start the new mission
        incident = inc;
        slotId = rq.getSlotId();
        workRemaining = rq.getWork() > 0 ? rq.getWork() : workDuration(inc);
        needsClearance = rq.isNeedsClearance();
        cleared = false;
        clearanceWait = 0;
        waitingExternal = false;
        onPathEnd = null;
        path.clear();
        path.addAll(route);
        state = State.EN_ROUTE;
        audit("MISSION_ACCEPTED", inc.getId(), getLocalName() + " leaves " + position + " towards ("
                + inc.getX() + "," + inc.getY() + "), " + path.size() + " steps");

        MissionReport ok = report("ACCEPTED", "", 0);
        reply.setPerformative(ACLMessage.INFORM);
        fill(reply, ok);
        return reply;
    }

    // ------------------------------------------------------------------ other messages

    private void onMessage(ACLMessage msg) {
        Object c = extract(msg);
        if (c instanceof PerimeterSecured) {
            PerimeterSecured ps = (PerimeterSecured) c;
            if (incident != null && incident.getId().equals(ps.getIncidentId())) {
                boolean already = cleared;
                cleared = true;
                if (!already && needsClearance) {
                    audit("CLEARANCE", incident.getId(), getLocalName() + " cleared to operate"
                            + (ps.isSecured() ? " (perimeter secured)" : " (proceeding without perimeter)"));
                }
            }
        } else if (c instanceof CorridorOpen) {
            CorridorOpen co = (CorridorOpen) c;
            if (getLocalName().equals(co.getUnit()) && incident != null
                    && incident.getId().equals(co.getIncidentId())) {
                corridorUntil = co.getExpiresAt();
                corridorIncident = co.getIncidentId();
                audit("CORRIDOR_ACTIVE", co.getIncidentId(), getLocalName() + " uses the emergency corridor ("
                        + Math.max(0, co.getExpiresAt() - System.currentTimeMillis()) + " ms left)");
            }
        } else if (c instanceof Release) {
            Release rel = (Release) c;
            if (incident != null && rel.getSlotId().equals(slotId)
                    && (state == State.EN_ROUTE || state == State.ON_SCENE)) {
                String old = incident.getId();
                reportMission("RELEASED", "replaced by a better unit", workRemaining);
                audit("RELEASED", old, getLocalName() + " stands down (replaced by a better unit)");
                clearMission();
                returnHome();
            }
        } else {
            handleExtra(msg, c);
        }
    }

    // ------------------------------------------------------------------ FSM tick

    private void step() {
        switch (state) {
            case IDLE:
                onIdleTick();
                break;
            case EN_ROUTE:
                advance();
                if (path.isEmpty()) arrive();
                else Logger.info(getLocalName() + " -> " + position + " (EN_ROUTE " + incident.getId() + ")");
                break;
            case ON_SCENE:
                work();
                break;
            case RETURNING:
                returningTick();
                break;
            default:
                break;
        }
    }

    private void advance() {
        int steps = corridorActive() ? Config.CORRIDOR_SPEED : 1;
        for (int i = 0; i < steps && !path.isEmpty(); i++) position = path.removeFirst();
    }

    private boolean corridorActive() {
        return incident != null && incident.getId().equals(corridorIncident)
                && System.currentTimeMillis() < corridorUntil;
    }

    private void arrive() {
        state = State.ON_SCENE;
        clearanceWait = 0;
        audit("ARRIVED", incident.getId(), getLocalName() + " on scene at " + position
                + (needsClearance && !cleared ? " (waiting for police clearance)" : ""));
        reportMission("ARRIVED", "", workRemaining);
    }

    private void work() {
        if (needsClearance && !cleared) {
            if (++clearanceWait > Config.CLEARANCE_TIMEOUT_TICKS) {
                cleared = true;
                audit("CLEARANCE", incident.getId(), getLocalName()
                        + " waited too long for the perimeter: proceeding on its own responsibility");
            }
            return;
        }
        workRemaining--;
        boolean exhausted = consumeResource();
        if (exhausted && workRemaining > 0) {
            String inc = incident.getId();
            reportMission("ABORT", "RESOURCE_DEPLETED", workRemaining);
            audit("ABORT", inc, getLocalName() + " resources exhausted, " + workRemaining + " ticks of work left");
            clearMission();
            returnHome();
            return;
        }
        if (workRemaining <= 0) complete();
    }

    private void complete() {
        String inc = incident.getId();
        missionsDone++;
        reportMission("COMPLETED", "", 0);
        audit("COMPLETED_ON_SCENE", inc, getLocalName() + " finished its work");
        clearMission();
        state = State.RETURNING;
        onSceneCompleted();
    }

    private void returningTick() {
        if (waitingExternal) {
            if (++externalWait > Config.HOSPITAL_WAIT_TICKS) {
                waitingExternal = false;
                audit("EXTERNAL_TIMEOUT", null, getLocalName() + " got no answer in time, going back to base");
                onExternalTimeout();
            }
            return;
        }
        advance();
        if (path.isEmpty()) {
            Runnable r = onPathEnd;
            onPathEnd = null;
            if (r != null) r.run(); else becomeIdle();
        } else if (++moveCounter % 4 == 0) {
            Logger.info(getLocalName() + " -> " + position + " (RETURNING)");
        }
    }

    protected void onExternalTimeout() { returnHome(); }

    // ------------------------------------------------------------------ helpers for subclasses

    protected void returnHome() {
        state = State.RETURNING;
        waitingExternal = false;
        onPathEnd = null;
        path.clear();
        path.addAll(movement.calculatePath(position, home));
        if (path.isEmpty()) becomeIdle();
    }

    protected void goTo(Position target, Runnable atEnd) {
        state = State.RETURNING;
        waitingExternal = false;
        path.clear();
        path.addAll(movement.calculatePath(position, target));
        onPathEnd = atEnd;
        if (path.isEmpty()) {
            Runnable r = onPathEnd;
            onPathEnd = null;
            if (r != null) r.run();
        }
    }

    protected void becomeIdle() {
        state = State.IDLE;
        resource = 1.0;
        path.clear();
        onPathEnd = null;
        Logger.info(getLocalName() + " is IDLE at " + position + " (available)");
        reportAvailable();
    }

    protected void clearMission() {
        incident = null;
        slotId = null;
        needsClearance = false;
        cleared = false;
        workRemaining = 0;
    }

    protected void stepAlongPath() {
        if (!path.isEmpty()) position = path.removeFirst();
    }

    protected Position randomCellNear(Position centre, int radius) {
        for (int i = 0; i < 20; i++) {
            int dx = (int) Math.round((Math.random() * 2 - 1) * radius);
            int dy = (int) Math.round((Math.random() * 2 - 1) * radius);
            Position p = new Position(centre.getX() + dx, centre.getY() + dy);
            if (MovementManager.reachable(p) && !p.equals(position)) return p;
        }
        return null;
    }

    protected LinkedList<Position> route(Position from, Position to) {
        return new LinkedList<Position>(movement.calculatePath(from, to));
    }

    // ------------------------------------------------------------------ reports to the dispatcher

    private MissionReport report(String event, String detail, int remaining) {
        MissionReport r = new MissionReport();
        r.setIncidentId(incident == null ? "-" : incident.getId());
        r.setSlotId(slotId == null ? "-" : slotId);
        r.setUnit(getLocalName());
        r.setEvent(event);
        r.setDetail(detail);
        r.setX(position.getX());
        r.setY(position.getY());
        r.setRemaining(remaining);
        r.setTimestamp(System.currentTimeMillis());
        return r;
    }

    protected void reportMission(String event, String detail, int remaining) {
        AID dispatcher = directory.first(Capabilities.DISPATCHER);
        if (dispatcher == null) return;
        sendPredicate(ACLMessage.INFORM, dispatcher, report(event, detail, remaining),
                "MISSION-" + (incident == null ? "-" : incident.getId()));
    }

    protected void reportAvailable() {
        AID dispatcher = directory.first(Capabilities.DISPATCHER);
        if (dispatcher == null) return;
        MissionReport r = new MissionReport();
        r.setIncidentId("-");
        r.setSlotId("-");
        r.setUnit(getLocalName());
        r.setEvent("AVAILABLE");
        r.setDetail(String.format(Locale.ROOT, "resource=%.2f", resource));
        r.setX(position.getX());
        r.setY(position.getY());
        r.setTimestamp(System.currentTimeMillis());
        sendPredicate(ACLMessage.INFORM, dispatcher, r, "UNIT-STATUS");
    }

    private static int parseInt(Object v, int fallback) {
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return fallback; }
    }
}
