package sruu.utils;

/** Simulation constants (single place to tune the demo). Read-only: not used to share agent state. */
public final class Config {
    public static final int GRID_W = 12;
    public static final int GRID_H = 12;
    /** Longest possible Manhattan distance on the grid (used to normalise the utility function). */
    public static final int D_MAX = (GRID_W - 1) + (GRID_H - 1);
    /** Normalisation bound for the estimated time of arrival, in ticks. */
    public static final double ETA_MAX = 40.0;

    /** Period of the movement/FSM TickerBehaviour of the units (ms). */
    public static final long TICK_MS = 500;
    /** Period at which the Dispatcher re-examines pending slots (ms). */
    public static final long RETRY_MS = 2000;
    /** Reply-by delay of a CFP (ms). */
    public static final long CFP_TIMEOUT_MS = 1500;
    /** Max waiting time before a primary / support slot is declared failed (ms). */
    public static final long PRIMARY_MAX_WAIT_MS = 90000;
    public static final long SUPPORT_MAX_WAIT_MS = 25000;

    /** Emergency corridor validity (ms) and speed bonus (cells per tick while active). */
    public static final long CORRIDOR_TTL_MS = 8000;
    public static final int CORRIDOR_SPEED = 2;

    /** A unit waiting for the police perimeter gives up after this many ticks (deadlock guard). */
    public static final int CLEARANCE_TIMEOUT_TICKS = 40;
    /** An ambulance waiting for a hospital assignment gives up after this many ticks. */
    public static final int HOSPITAL_WAIT_TICKS = 20;

    /** Dispatcher: margin by which a new offer must beat the current one to trigger a re-assignment. */
    public static final double REASSIGN_MARGIN = 0.10;
    /** Dispatcher: severity gap required to pre-empt a unit that is already working. */
    public static final int PREEMPT_SEVERITY_GAP = 2;
    /** Dispatcher: a unit committed for less than this long cannot be pre-empted (avoids ping-pong). */
    public static final long PREEMPT_MIN_AGE_MS = 3000;
    /** Dispatcher: utility discount applied to a pre-empting offer (the abandoned mission has a cost). */
    public static final double PREEMPT_FACTOR = 0.70;

    public static final String LOG_DIR = "logs";

    private Config() {}
}
