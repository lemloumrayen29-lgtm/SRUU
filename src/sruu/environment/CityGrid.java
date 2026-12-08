package sruu.environment;

import sruu.model.Position;

/** Rectangular urban grid (2D integer coordinates). */
public class CityGrid {
    private final int width, height;
    public CityGrid(int width, int height) { this.width = width; this.height = height; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public boolean isValidPosition(Position p) {
        return p != null && p.getX() >= 0 && p.getY() >= 0 && p.getX() < width && p.getY() < height;
    }
}
