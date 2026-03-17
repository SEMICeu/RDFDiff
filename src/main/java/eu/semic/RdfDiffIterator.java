package eu.semic;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.util.Models;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryResult;

import java.util.*;

public class RdfDiffIterator implements Iterator<CrudEvent> {
    private final RepositoryConnection leftConnection;
    private final RepositoryConnection rightConnection;

    private final SubjectsIterator leftSubjects;
    private final SubjectsIterator rightSubjects;

    private IRI leftSubjectCursor;
    private IRI rightSubjectCursor;

    public RdfDiffIterator(RepositoryConnection leftConnection, RepositoryConnection rightConnection) {
        this.leftConnection = leftConnection;
        this.rightConnection = rightConnection;
        // Get an iterator for both repositories. The iterator will output subjects in ascending alphabetical order.
        // This way, we can do kind of a 'merge sort'
        this.leftSubjects =  new SubjectsIterator(this.leftConnection);;
        this.rightSubjects =  new SubjectsIterator(this.rightConnection);;

        if (leftSubjects.hasNext()) leftSubjectCursor = leftSubjects.next();
        if (rightSubjects.hasNext()) rightSubjectCursor = rightSubjects.next();
    }

    @Override
    public boolean hasNext() {
        return leftSubjectCursor != null || rightSubjectCursor != null;
    }

    @Override
    public CrudEvent next() {
        if (!hasNext()) throw new NoSuchElementException();

        // Subject exists in right graph only (no more result in left)
        if (leftSubjectCursor == null) {

            CrudEvent event = new CrudEvent(CrudType.CREATE, rightSubjectCursor, getCBDFromRightRepo());
            advanceRight();
            return event;
        }
        // Subject exists in left graph only (no more result in right)
        else if (rightSubjectCursor == null) {
            CrudEvent event = new CrudEvent(CrudType.DELETE, leftSubjectCursor);
            advanceLeft();
            return event;
        }
        // Subject exists in left and right graph
        else if (leftSubjectCursor.toString().compareTo(rightSubjectCursor.toString()) == 0) {
            // Advance both
            Model CBDLeft = getCBDFromLeftRepo();
            Model CBDRight = getCBDFromRightRepo();
            // When the two graphs are isomorphic, nothing has changed.
            if (Models.isomorphic(CBDLeft, CBDRight)) {
                CrudEvent event = new CrudEvent(CrudType.NOOP, leftSubjectCursor);
                advanceLeft();
                advanceRight();
                return event;
            }
            // Update
            CrudEvent event = new CrudEvent(CrudType.UPDATE, leftSubjectCursor, CBDRight);
            advanceLeft();
            advanceRight();
            return event;
        }
        // Subject exists in left graph only
        else if (leftSubjectCursor.toString().compareTo(rightSubjectCursor.toString()) <= 0) {
            CrudEvent event = new CrudEvent(CrudType.DELETE, leftSubjectCursor);
            advanceLeft();
            return event;
        }
        // Subject exists in right graph only
        CrudEvent event = new CrudEvent(CrudType.CREATE, rightSubjectCursor, getCBDFromRightRepo());
        advanceRight();
        return event;
    }

    // Go to the next subject of the left graph.
    public void advanceLeft() {
        leftSubjectCursor = leftSubjects.hasNext() ? leftSubjects.next() : null;
    }

    // Go to the next subject of the right graph.
    public void advanceRight() {
        rightSubjectCursor = rightSubjects.hasNext() ? rightSubjects.next() : null;
    }

    public Model getCBDFromLeftRepo() {
        return getCBDFromRepo(leftConnection, leftSubjectCursor);
    }

    public Model getCBDFromRightRepo() {
        return getCBDFromRepo(rightConnection, rightSubjectCursor);
    }

    // Get the full Concise Bounded Description (CBD), aka 'the entity' (all triples of a given subject).
    public Model getCBDFromRepo(RepositoryConnection connection, IRI rootSubject) {
        Stack<Resource> subjectStack = new Stack<>();
        LinkedHashModel CBDModel = new LinkedHashModel();
        subjectStack.push(rootSubject);

        List<Resource> processedNodes =  new ArrayList<>();
        // BNodes can be nested with unknown depth
        // as I don't like debugging recursive functions, and want to be able to detect cycles,
        // handle it with a stack.
        while (!subjectStack.isEmpty()) {
            Resource subject = subjectStack.pop();
            processedNodes.add(subject); // To prevent endless recursion
            RepositoryResult<Statement> statements = connection.getStatements(subject, null, null);
            while (statements.hasNext()) {
                Statement statement = statements.next();
                CBDModel.add(statement);
                if (statement.getObject().isBNode()) {
                    Resource bnode = (Resource) statement.getObject();
                    // @todo Allow cycles in BNodes? We could just call next() here...
                    if (processedNodes.contains(bnode)) {
                        throw new RuntimeException("Cycle in BNode");
                    }
                    subjectStack.push(bnode);
                }
            }
        }

        return CBDModel;
    }

}