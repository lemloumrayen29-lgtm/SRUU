package sruu.decision;

import sruu.ontology.Offer;
import sruu.utils.Config;

/**
 * Utility function used by the Dispatcher to rank the PROPOSE messages of a Contract Net.
 *
 *   U = wD*D + wE*E + wM*M + wL*(1-L)                              (all terms in [0,1])
 *
 *   D = 1 - distance / D_MAX             closeness (Manhattan distance unit -> incident)
 *   E = 1 - eta / ETA_MAX                speed (estimated time of arrival, in ticks, from BFS path)
 *   M = fit(incidentType, unitKind) * (0.5 + 0.5*resource)   type match, discounted by remaining resources
 *   L = workload                         0 = fresh unit, 1 = saturated / already busy
 *
 * The weights depend on the severity s in [1,5] through sigma = (s-1)/4:
 *   wD = 0.20   wM = 0.30   wE = 0.25 + 0.20*sigma   wL = 0.25 - 0.20*sigma    (sum = 1 for every sigma)
 * Urgent incidents therefore favour speed; minor incidents favour fair sharing of the workload.
 * A unit that would have to abandon a running mission (pre-emption) is discounted by PREEMPT_FACTOR.
 */
public final class UtilityFunction {
    private UtilityFunction() {}

    public static double sigma(int severity) {
        int s = Math.max(1, Math.min(5, severity));
        return (s - 1) / 4.0;
    }

    public static double[] weights(int severity) {
        double sg = sigma(severity);
        return new double[] { 0.20, 0.25 + 0.20 * sg, 0.30, 0.25 - 0.20 * sg };   // wD, wE, wM, wL
    }

    /** How well a kind of unit fits an incident type (declared knowledge of the Dispatcher). */
    public static double fit(String incidentType, String unitKind) {
        if ("FIRE".equals(incidentType)) {
            if ("FIREFIGHTER".equals(unitKind)) return 1.0;
            if ("POLICE".equals(unitKind)) return 0.9;
        } else if ("MEDICAL".equals(incidentType)) {
            if ("AMBULANCE".equals(unitKind)) return 1.0;
        } else if ("STRUCTURAL_COLLAPSE".equals(incidentType)) {
            if ("FIREFIGHTER".equals(unitKind)) return 1.0;
            if ("AMBULANCE".equals(unitKind)) return 0.95;
            if ("POLICE".equals(unitKind)) return 0.9;
        } else if ("BIOHAZARD".equals(incidentType) || "CRYOGENIC_LEAK".equals(incidentType)) {
            if ("BCU".equals(unitKind)) return 1.0;
            if ("AMBULANCE".equals(unitKind) || "POLICE".equals(unitKind)) return 0.8;
        }
        return 0.5;
    }

    public static double score(String incidentType, int severity, Offer o, boolean preempting) {
        double[] w = weights(severity);
        double d = clamp(1.0 - o.getDistance() / (double) Config.D_MAX);
        double e = clamp(1.0 - o.getEta() / Config.ETA_MAX);
        double m = clamp(fit(incidentType, o.getUnitKind()) * (0.5 + 0.5 * clamp(o.getResource())));
        double l = clamp(o.getWorkload());
        double u = w[0] * d + w[1] * e + w[2] * m + w[3] * (1.0 - l);
        return preempting ? u * Config.PREEMPT_FACTOR : u;
    }

    private static double clamp(double v) { return Math.max(0.0, Math.min(1.0, v)); }
}
