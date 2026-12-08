package sruu.ontology;

import jade.content.lang.sl.SLCodec;
import jade.content.onto.BeanOntology;
import jade.content.onto.BeanOntologyException;
import jade.content.onto.Ontology;

/**
 * EmergencyOntology: formal vocabulary of the SRUU messages (concepts, predicates, agent actions).
 * Content language: FIPA-SL. Built with JADE's BeanOntology from the bean classes of this package.
 */
public final class EmergencyOntology {
    public static final String NAME = "EmergencyOntology";
    public static final SLCodec CODEC = new SLCodec();
    private static Ontology instance;

    private EmergencyOntology() {}

    public static synchronized Ontology getInstance() {
        if (instance == null) {
            try {
                BeanOntology o = new BeanOntology(NAME);
                o.add(IncidentInfo.class);
                o.add(Alert.class);
                o.add(Offer.class);
                o.add(MissionReport.class);
                o.add(PerimeterSecured.class);
                o.add(CorridorOpen.class);
                o.add(CorridorClosed.class);
                o.add(HospitalAssignment.class);
                o.add(HospitalStatus.class);
                o.add(Saturation.class);
                o.add(LogEvent.class);
                o.add(Respond.class);
                o.add(RequestCorridor.class);
                o.add(RequestHospital.class);
                o.add(AdmitPatient.class);
                o.add(Release.class);
                instance = o;
            } catch (BeanOntologyException e) {
                throw new IllegalStateException("Cannot build EmergencyOntology", e);
            }
        }
        return instance;
    }
}
