package sruu.environment;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import sruu.model.Position;

/** Breadth-first shortest path on the 4-connected grid, avoiding obstacles. */
public class PathFinder {
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private final CityMap map;

    public PathFinder(CityMap map) { this.map = map; }

    /** Returns the cells to walk (start excluded, destination included); empty if unreachable or already there. */
    public List<Position> findPath(Position start, Position destination) {
        if (start == null || destination == null || !map.isAccessible(destination)) {
            return Collections.emptyList();
        }
        Queue<Position> queue = new LinkedList<Position>();
        Map<Position, Position> previous = new HashMap<Position, Position>();
        Set<Position> visited = new HashSet<Position>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            Position current = queue.poll();
            if (current.equals(destination)) break;
            for (int[] d : DIRS) {
                Position next = new Position(current.getX() + d[0], current.getY() + d[1]);
                if (map.isAccessible(next) && visited.add(next)) {
                    previous.put(next, current);
                    queue.add(next);
                }
            }
        }
        if (!visited.contains(destination)) return Collections.emptyList();
        LinkedList<Position> path = new LinkedList<Position>();
        Position step = destination;
        while (step != null && !step.equals(start)) {
            path.addFirst(step);
            step = previous.get(step);
        }
        return path;
    }
}
