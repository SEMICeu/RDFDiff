package eu.semic;
import java.util.Iterator;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.query.BindingSet;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.repository.RepositoryConnection;

// This is a convenience wrapper for giving emitting one subject at a time, in order.
public class SubjectsIterator implements Iterator<IRI> {
    private int offset = 0;
    private final RepositoryConnection connection;

    public SubjectsIterator(RepositoryConnection connection) {
        this.connection = connection;
    }

    @Override
    public boolean hasNext() {
        IRI next = nextSubject();
        if (next == null) {
            return false;
        }
        return next.isIRI();
    }

    @Override
    public IRI next() {
        IRI next = nextSubject();
        offset++;
        return next;
    }

    private IRI nextSubject() {
        // The offset approach should be replaced by a cursor where possible.
        // If a cursor implementation isn't feasible, fetching a few hundred subjects at a time
        // and caching them on this class is probably a good idea to reduce round trips to the db.
        IRI iri = null;
        String queryString = """
        SELECT DISTINCT ?s
        WHERE {
            ?s ?p ?o .
            FILTER(isIRI(?s))
        }
        ORDER BY ?s
        LIMIT 1""" +
                "\n OFFSET " + this.offset;

        TupleQuery query = this.connection.prepareTupleQuery(queryString);

        try (TupleQueryResult result = query.evaluate()) {
            // we just iterate over all solutions in the result...
            for (BindingSet solution : result) {
                iri = (IRI) solution.getValue("s");
            }
        }

        return iri;
    }
}