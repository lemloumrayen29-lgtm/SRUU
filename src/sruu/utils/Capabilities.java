package sruu.utils;

/** DF service types (capabilities). No agent name is ever hard-coded: everything is found via the DF. */
public final class Capabilities {
    public static final String MEDICAL = "MEDICAL";
    public static final String FIRE = "FIRE";
    public static final String RESCUE = "RESCUE";
    public static final String CROWD_CONTROL = "CROWD_CONTROL";
    public static final String PERIMETER = "PERIMETER";
    public static final String BIOHAZARD_CONTAINMENT = "BIOHAZARD_CONTAINMENT";
    public static final String DISPATCHER = "DISPATCHER";
    public static final String MEDICAL_COORDINATION = "MEDICAL_COORDINATION";
    public static final String HOSPITAL = "HOSPITAL";
    public static final String TRAFFIC_CONTROL = "TRAFFIC_CONTROL";
    public static final String INCIDENT_LOGGER = "INCIDENT_LOGGER";

    public static final String[] DISPATCH_CAPABILITIES = {
        MEDICAL, FIRE, RESCUE, CROWD_CONTROL, PERIMETER, BIOHAZARD_CONTAINMENT };

    private Capabilities() {}
}
