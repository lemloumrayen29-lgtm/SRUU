package sruu.ontology;

import jade.content.Predicate;

/** INFORM MedicalCoordinator -> Dispatcher: all hospitals are full. */
public class Saturation implements Predicate {
    private static final long serialVersionUID = 1L;
    private String detail;

    public Saturation() {}

    public String getDetail() { return detail; }
    public void setDetail(String v) { this.detail = v; }
}
