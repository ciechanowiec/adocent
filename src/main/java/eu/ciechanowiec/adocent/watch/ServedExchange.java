package eu.ciechanowiec.adocent.watch;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;

/**
 * One request to the preview server, answered once.
 *
 * <p>Every answer forbids caching, because the same address answers with a newer rendering after
 * every update, and forbids reading a body as another type than the one it is sent as. A browser
 * that went away before the answer was sent leaves nobody to tell, so a write that fails ends the
 * answer quietly. Closing an exchange closes the body written to it, and a body of no bytes is sent
 * with the length the server reads as an unknown one, which a browser reads to its end at once.
 */
final class ServedExchange {

    private static final int OK = 200;

    private static final int NO_BODY = -1;

    private static final int STREAMED = 0;

    private final HttpExchange exchange;

    /**
     * Answers one request.
     *
     * @param exchange the request and the answer the server writes to it
     */
    ServedExchange(HttpExchange exchange) {
        this.exchange = exchange;
    }

    /**
     * Answers with a body.
     *
     * @param type the content type of the body
     * @param body the body
     */
    void answered(String type, byte[] body) {
        this.completed(() -> this.sent(type, body));
        this.exchange.close();
    }

    /**
     * Answers with a status and no body.
     *
     * @param status the status of the answer
     */
    void refused(int status) {
        this.completed(() -> this.exchange.sendResponseHeaders(status, NO_BODY));
        this.exchange.close();
    }

    /**
     * Opens an answer whose body is written while the answer lasts.
     *
     * @param type the content type of the body
     * @return the body, or nothing when the browser went away before the answer opened
     */
    Optional<OutputStream> opened(String type) {
        return Optional.of(this.exchange)
            .filter(_ -> this.completed(() -> this.started(type, STREAMED)))
            .map(HttpExchange::getResponseBody);
    }

    private void sent(String type, byte[] body) throws IOException {
        this.started(type, body.length);
        try (OutputStream written = this.exchange.getResponseBody()) {
            written.write(body);
        }
    }

    private void started(String type, long length) throws IOException {
        this.headed(type);
        this.exchange.sendResponseHeaders(OK, length);
    }

    /*
     * A step that fails ends the exchange, because the browser it was for has gone away.
     */
    private boolean completed(Step step) {
        try {
            step.taken();
            return true;
        } catch (IOException _) {
            this.exchange.close();
            return false;
        }
    }

    private void headed(String type) {
        this.exchange.getResponseHeaders().set("Content-Type", type);
        this.exchange.getResponseHeaders().set("Cache-Control", "no-store");
        this.exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
    }

    @FunctionalInterface
    private interface Step {

        void taken() throws IOException;
    }
}
