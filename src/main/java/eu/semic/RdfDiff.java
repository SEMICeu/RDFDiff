package eu.semic;

import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.sail.memory.MemoryStore;

import java.io.IOException;
import java.io.InputStream;


public class RdfDiff {

    public static void main(String[] args) throws  RepositoryException {
        // Setup two repositories. As we are diffing, we have a left graph representing the old version
        // and a right graph representing the new version.
        // In this test, two in memory stores are used.
        Repository leftRepo = new SailRepository(new MemoryStore());
        leftRepo.init();
        Repository rightRepo = new SailRepository(new MemoryStore());
        rightRepo.init();

        try  {
            RepositoryConnection leftConn = leftRepo.getConnection();
            RepositoryConnection rightConn = rightRepo.getConnection();
            InputStream leftIn = RdfDiff.class.getResourceAsStream("/left.ttl");
            if (leftIn == null) {
                throw new RuntimeException("left.ttl not found on classpath");
            }
            leftConn.add(leftIn, "http://example.com/base/", RDFFormat.TURTLE);
            InputStream rightIn = RdfDiff.class.getResourceAsStream("/right.ttl");
            if (rightIn == null) {
                throw new RuntimeException("right.ttl not found on classpath");
            }
            rightConn.add(rightIn, "http://example.com/base/", RDFFormat.TURTLE);

            System.out.println("Left repository size: " + leftConn.size());
            System.out.println("Right repository size: " + rightConn.size());

            RdfDiffIterator merge = new RdfDiffIterator(leftConn, rightConn);
            while (merge.hasNext()) {
                CrudEvent event = merge.next();
                if (event.isNoOpEvent()) {
                    // A no-op event is emitted when nothing changed for a given subject.
                    // We don't want to emit an event in this case, so let's skip it.
                    continue;
                }
                System.out.println("-----------------------------");
                System.out.println("Event for " + event.hasSubject());
                System.out.println("Event type " + event.getType());
                // This is where you want to wrap your object in some sort of container
                // (and push it to the LDES server)
                // Depending on the transactionality required, pushing the event might need to happen in one go.
                // Perhaps a transaction needs to be start and committed outside this loop...
                Rio.write(event.hasGraph(), System.out, RDFFormat.TURTLE);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}