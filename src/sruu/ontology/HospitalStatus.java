package sruu.ontology;

import jade.content.Predicate;

/** INFORM Hospital -> MedicalCoordinator: available beds. */
public class HospitalStatus implements Predicate {
    private static final long serialVersionUID = 1L;
    private String name;
    private int x;
    private int y;
    private int beds;
    private int capacity;

    public HospitalStatus() {}

    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public int getX() { return x; }
    public void setX(int v) { this.x = v; }
    public int getY() { return y; }
    public void setY(int v) { this.y = v; }
    public int getBeds() { return beds; }
    public void setBeds(int v) { this.beds = v; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int v) { this.capacity = v; }
}
