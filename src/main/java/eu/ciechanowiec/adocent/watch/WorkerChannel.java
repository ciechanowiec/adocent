package eu.ciechanowiec.adocent.watch;

import java.io.BufferedReader;

/**
 * The line-by-line connection to the copy of adocent that renders and lints for a preview.
 *
 * <p>Requests go out one line each and answers come back one line each, which is the whole of what
 * the host needs from the other side. Where the other side runs is the business of whoever made the
 * connection: on a host it is a container of the runtime image.
 */
public interface WorkerChannel extends AutoCloseable {

    /**
     * Writes one request.
     *
     * @param line the line holding the request
     * @return whether the line reached the other side, which a channel that ended doesn't take
     */
    boolean sent(String line);

    /**
     * Gives the lines the other side answers with, until it ends.
     *
     * @return the answers, one to a line
     */
    BufferedReader answers();

    /**
     * Ends the connection, and with it the other side.
     */
    @Override
    void close();
}
