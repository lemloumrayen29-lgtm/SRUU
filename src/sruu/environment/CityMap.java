package sruu.environment;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import sruu.model.Position;
import sruu.utils.Config;

/**
 * Static city layout (grid + blocked cells such as buildings).
 * The layout is immutable configuration, NOT agent state: positions of agents are never stored here.
 */
public final class CityMap {
    private static final CityMap DEFAULT = new CityMap(new CityGrid(Config.GRID_W, Config.GRID_H));

    private final CityGrid grid;
    private final Set<Position> obstacles = new HashSet<Position>();

    private CityMap(CityGrid grid) {
        this.grid = grid;
        for (int y = 1; y <= 4; y++) obstacles.add(new Position(5, y));   // vertical block
        obstacles.add(new Position(2, 7));
        obstacles.add(new Position(3, 7));
        for (int x = 7; x <= 9; x++) obstacles.add(new Position(x, 8));    // horizontal block
    }

    public static CityMap getDefault() { return DEFAULT; }
    public CityGrid getGrid() { return grid; }
    public Set<Position> getObstacles() { return Collections.unmodifiableSet(obstacles); }
    public boolean isAccessible(Position p) { return grid.isValidPosition(p) && !obstacles.contains(p); }
}
