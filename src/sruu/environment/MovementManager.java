package sruu.environment;

import java.util.List;
import sruu.model.Position;

/** Computes the route a unit will then follow incrementally, one step per tick. */
public class MovementManager {
    private final PathFinder pathFinder;
    public MovementManager(CityMap map) { this.pathFinder = new PathFinder(map); }
    public List<Position> calculatePath(Position start, Position destination) {
        return pathFinder.findPath(start, destination);
    }
    /** True if the cell can be a destination (inside the grid and not blocked). */
    public static boolean reachable(Position p) { return CityMap.getDefault().isAccessible(p); }
}
