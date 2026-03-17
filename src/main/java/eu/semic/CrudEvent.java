package eu.semic;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;

enum CrudType {
    CREATE,
    UPDATE,
    NOOP,
    DELETE;
}
public class CrudEvent {
    private final CrudType type;
    private final Model graph;
    private final IRI subject;


    CrudEvent(CrudType type, IRI subject, Model graph) {
        this.type = type;
        this.subject = subject;
        this.graph = graph;
    }

    CrudEvent(CrudType type, IRI subject) {
        this.type = type;
        this.subject = subject;
        this.graph = new LinkedHashModel();
    }

    public String getType() {
        return switch (this.type) {
            case NOOP -> "NO-OP";
            case CREATE -> "Create";
            case DELETE -> "Delete";
            case UPDATE -> "Update";
        };
    }
    public IRI hasSubject() {
        return this.subject;
    }
    public Model hasGraph() {
        return this.graph;
    }

    public boolean isNoOpEvent() {
        return (this.type == CrudType.NOOP );
    }
}
