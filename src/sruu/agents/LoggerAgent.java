package sruu.agents;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import sruu.ontology.EmergencyOntology;
import sruu.ontology.LogEvent;
import sruu.utils.Capabilities;
import sruu.utils.Config;
import sruu.utils.Logger;

/**
 * Passive audit agent: it only RECEIVES INFORM(LogEvent) and never sends anything that could alter the system.
 * Produces, in the "logs" folder:
 *   sruu_audit.log   structured journal (one line per event: time | category | incident | source | details)
 *   sruu_audit.csv   same events, machine readable
 *   sruu_report.txt  final report: response times, resolution times, unresolved incidents, aborts, re-assignments...
 * The report is rewritten as soon as new events arrive and printed to the console once all incidents are settled.
 */
public class LoggerAgent extends BaseAgent {
    private static final long serialVersionUID = 1L;

    static class Inc {
        String id, type = "?", sev = "?";
        long detected, firstArrival, resolved;
        boolean unresolved;
        int aborts, reassigns, preempts;
    }

    private final SimpleDateFormat stamp = new SimpleDateFormat("HH:mm:ss.SSS");
    private final Map<String, Inc> incidents = new LinkedHashMap<String, Inc>();
    private final Map<String, Integer> categoryCount = new TreeMap<String, Integer>();
    private final Map<String, Integer> assignmentsPerUnit = new TreeMap<String, Integer>();
    private final List<String> alerts = new ArrayList<String>();
    private PrintWriter auditLog, csv;
    private boolean dirty = false;
    private int printedFor = -1;
    private long firstEvent = 0, lastEvent = 0;
    private static final Pattern UNIT = Pattern.compile("unit=(\\S+)");
    private static final Pattern TYPE = Pattern.compile("type=(\\S+) sev=(\\d)");

    @Override
    protected void setup() {
        initOntology();
        registerServices("Incident Logger", Capabilities.INCIDENT_LOGGER);
        File dir = new File(Config.LOG_DIR);
        dir.mkdirs();
        try {
            auditLog = new PrintWriter(new FileWriter(new File(dir, "sruu_audit.log"), false), true);
            csv = new PrintWriter(new FileWriter(new File(dir, "sruu_audit.csv"), false), true);
            auditLog.println("# SRUU audit journal - time | category | incident | source | details");
            csv.println("timestamp_ms;time;category;incident;source;details");
        } catch (IOException e) {
            Logger.error("Logger cannot open the log files: " + e.getMessage());
        }
        Logger.info("Logger ready, writing to " + dir.getAbsolutePath());

        final MessageTemplate t = MessageTemplate.and(MessageTemplate.MatchOntology(EmergencyOntology.NAME),
                MessageTemplate.MatchPerformative(ACLMessage.INFORM));
        addBehaviour(new CyclicBehaviour(this) {
            private static final long serialVersionUID = 1L;
            @Override
            public void action() {
                ACLMessage msg = receive(t);
                if (msg == null) { block(); return; }
                Object c = extract(msg);
                if (c instanceof LogEvent) record((LogEvent) c);
            }
        });

        addBehaviour(new TickerBehaviour(this, 2000) {
            private static final long serialVersionUID = 1L;
            @Override
            protected void onTick() {
                if (dirty) { writeReport(false); dirty = false; }
                int closed = 0;
                for (Inc i : incidents.values()) if (i.resolved > 0 || i.unresolved) closed++;
                if (!incidents.isEmpty() && closed == incidents.size() && printedFor != incidents.size()
                        && System.currentTimeMillis() - lastEvent > 3000) {
                    printedFor = incidents.size();
                    writeReport(true);
                }
            }
        });
    }

    private void record(LogEvent e) {
        if (firstEvent == 0) firstEvent = e.getTimestamp();
        lastEvent = System.currentTimeMillis();
        String time = stamp.format(new Date(e.getTimestamp()));
        String details = e.getDetails() == null ? "" : e.getDetails();
        if (auditLog != null) {
            auditLog.println(time + " | " + pad(e.getCategory(), 18) + " | " + pad(e.getIncidentId(), 12) + " | "
                    + pad(e.getSource(), 14) + " | " + details);
            csv.println(e.getTimestamp() + ";" + time + ";" + e.getCategory() + ";" + e.getIncidentId() + ";"
                    + e.getSource() + ";\"" + details.replace("\"", "'") + "\"");
        }
        String cat = e.getCategory();
        Integer n = categoryCount.get(cat);
        categoryCount.put(cat, n == null ? 1 : n + 1);

        Inc inc = null;
        if (e.getIncidentId() != null && !"-".equals(e.getIncidentId())) {
            inc = incidents.get(e.getIncidentId());
            if (inc == null && "INCIDENT_DETECTED".equals(cat)) {
                inc = new Inc();
                inc.id = e.getIncidentId();
                incidents.put(inc.id, inc);
            }
        }
        if ("INCIDENT_DETECTED".equals(cat) && inc != null) {
            inc.detected = e.getTimestamp();
            Matcher m = TYPE.matcher(details);
            if (m.find()) { inc.type = m.group(1); inc.sev = m.group(2); }
        } else if (inc != null) {
            if ("FIRST_ARRIVAL".equals(cat)) inc.firstArrival = e.getTimestamp();
            else if ("INCIDENT_RESOLVED".equals(cat)) inc.resolved = e.getTimestamp();
            else if ("INCIDENT_UNRESOLVED".equals(cat)) inc.unresolved = true;
            else if ("ABORT".equals(cat) && "dispatcher".equals(e.getSource())) inc.aborts++;
            else if ("REASSIGN".equals(cat) && details.startsWith("slot ")) inc.reassigns++;
            else if ("REASSIGN".equals(cat)) inc.reassigns++;
            else if ("PREEMPT".equals(cat)) inc.preempts++;
        }
        if ("ASSIGNED".equals(cat)) {
            Matcher m = UNIT.matcher(details);
            if (m.find()) {
                Integer k = assignmentsPerUnit.get(m.group(1));
                assignmentsPerUnit.put(m.group(1), k == null ? 1 : k + 1);
            }
        }
        if ("SATURATION".equals(cat) || "SLOT_FAILED".equals(cat) || "NO_UNIT".equals(cat)) {
            alerts.add(time + " " + cat + " " + e.getIncidentId() + " " + details);
        }
        dirty = true;
    }

    private void writeReport(boolean toConsole) {
        StringBuilder sb = new StringBuilder();
        sb.append("==============================================================================\n");
        sb.append(" SRUU - INCIDENT RESPONSE REPORT  (generated ")
          .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())).append(")\n");
        sb.append("==============================================================================\n");
        sb.append(String.format(Locale.ROOT, "%-14s %-20s %-4s %-10s %-10s %-10s %s%n",
                "Incident", "Type", "Sev", "Response", "Resolution", "Status", "Aborts/Reassign/Preempt"));
        double sumResp = 0, sumRes = 0, maxResp = 0, minResp = Double.MAX_VALUE;
        int nResp = 0, nRes = 0, unresolved = 0, open = 0, aborts = 0, reassigns = 0, preempts = 0;
        for (Inc i : incidents.values()) {
            String resp = "-", res = "-", status;
            if (i.firstArrival > 0 && i.detected > 0) {
                double r = (i.firstArrival - i.detected) / 1000.0;
                resp = String.format(Locale.ROOT, "%.1f s", r);
                sumResp += r; nResp++; maxResp = Math.max(maxResp, r); minResp = Math.min(minResp, r);
            }
            if (i.resolved > 0) {
                double r = (i.resolved - i.detected) / 1000.0;
                res = String.format(Locale.ROOT, "%.1f s", r);
                sumRes += r; nRes++;
                status = "RESOLVED";
            } else if (i.unresolved) { status = "UNRESOLVED"; unresolved++; }
            else { status = "IN PROGRESS"; open++; }
            aborts += i.aborts; reassigns += i.reassigns; preempts += i.preempts;
            sb.append(String.format(Locale.ROOT, "%-14s %-20s %-4s %-10s %-10s %-10s %d / %d / %d%n",
                    i.id, i.type, i.sev, resp, res, status, i.aborts, i.reassigns, i.preempts));
        }
        sb.append("------------------------------------------------------------------------------\n");
        sb.append(String.format(Locale.ROOT, "Incidents detected          : %d%n", incidents.size()));
        sb.append(String.format(Locale.ROOT, "  resolved                  : %d%n", nRes));
        sb.append(String.format(Locale.ROOT, "  unresolved (given up)     : %d%n", unresolved));
        sb.append(String.format(Locale.ROOT, "  still in progress         : %d%n", open));
        if (nResp > 0) {
            sb.append(String.format(Locale.ROOT, "Average response time       : %.2f s  (min %.1f s, max %.1f s)%n",
                    sumResp / nResp, minResp, maxResp));
        } else sb.append("Average response time       : n/a\n");
        sb.append(nRes > 0 ? String.format(Locale.ROOT, "Average resolution time     : %.2f s%n", sumRes / nRes)
                           : "Average resolution time     : n/a\n");
        sb.append(String.format(Locale.ROOT, "Unit aborts                 : %d%n", aborts));
        sb.append(String.format(Locale.ROOT, "Re-assignments              : %d (of which pre-emptions: %d)%n", reassigns, preempts));
        sb.append(String.format(Locale.ROOT, "Hospital saturation alerts  : %d%n", count("SATURATION")));
        sb.append(String.format(Locale.ROOT, "Slots abandoned (no unit)   : %d%n", count("SLOT_FAILED")));
        sb.append(String.format(Locale.ROOT, "Emergency corridors opened  : %d%n", count("CORRIDOR_OPENED")));
        sb.append(String.format(Locale.ROOT, "Patients delivered          : %d%n", count("PATIENT_DELIVERED")));
        sb.append("Assignments per unit        : ").append(assignmentsPerUnit).append("\n");
        sb.append("Event counts                : ").append(categoryCount).append("\n");
        if (!alerts.isEmpty()) {
            sb.append("------------------------------------------------------------------------------\n");
            sb.append("Notable events (queued / failed / saturation):\n");
            int from = Math.max(0, alerts.size() - 12);
            for (int k = from; k < alerts.size(); k++) sb.append("  ").append(alerts.get(k)).append("\n");
        }
        sb.append("==============================================================================\n");

        try {
            PrintWriter w = new PrintWriter(new FileWriter(new File(Config.LOG_DIR, "sruu_report.txt"), false));
            w.print(sb);
            w.close();
        } catch (IOException e) {
            Logger.error("Cannot write report: " + e.getMessage());
        }
        if (toConsole) {
            System.out.println();
            System.out.print(sb);
            System.out.println();
        }
    }

    private int count(String cat) { Integer n = categoryCount.get(cat); return n == null ? 0 : n; }

    private static String pad(String s, int n) {
        if (s == null) s = "";
        StringBuilder b = new StringBuilder(s);
        while (b.length() < n) b.append(' ');
        return b.toString();
    }

    @Override
    protected void takeDown() {
        writeReport(false);
        if (auditLog != null) auditLog.close();
        if (csv != null) csv.close();
        super.takeDown();
    }
}
