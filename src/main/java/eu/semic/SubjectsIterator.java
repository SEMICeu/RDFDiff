package eu.semic;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.query.BindingSet;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.repository.RepositoryConnection;

// This is a convenience wrapper for giving emitting one subject at a time, in order.
public class SubjectsIterator implements Iterator<IRI> {
    private int offset = 0;
    private IRI next;
    private final RepositoryConnection connection;

    Deque<IRI> queue = new ArrayDeque<>();

    public SubjectsIterator(RepositoryConnection connection) {
        this.connection = connection;
    }

    @Override
    public boolean hasNext() {
        if (next == null)
            next = nextSubject();
        if (next == null) {
            return false;
        }
        return next.isIRI();
    }

    @Override
    public IRI next() {
        IRI _next = next;
        next = null;
        offset++;
        return _next;
    }

    private IRI nextSubject() {
        // The offset approach should be replaced by a cursor where possible.
        next = queue.pollFirst();
        if (next != null)
            return next;

        String queryString = """
        SELECT DISTINCT ?s
        WHERE {
            ?s ?p ?o .
            FILTER(isIRI(?s))
        }
        ORDER BY ?s
        LIMIT 250""" +
                "\n OFFSET " + this.offset;

        TupleQuery query = this.connection.prepareTupleQuery(queryString);

        try (TupleQueryResult result = query.evaluate()) {
            // we just iterate over all solutions in the result...
            for (BindingSet solution : result) {
                queue.add((IRI) solution.getValue("s"));
            }
        }

        return queue.pollFirst();
    }
}