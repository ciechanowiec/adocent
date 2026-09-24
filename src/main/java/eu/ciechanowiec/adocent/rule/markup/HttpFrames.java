package eu.ciechanowiec.adocent.rule.markup;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One reading of a block as a stream of complete HTTP/1.1 messages.
 *
 * <p>Each message is a request or a response by its own start line, so a block may show pipelined
 * requests, an exchange, or several exchanges. Empty lines before a message are skipped: a server
 * ignores them before a request, and a block needs one to separate a message from the body before it.
 * A response offers every place its body can end, and the offsets still to read are kept in a work
 * list with every offset read once, so neither many messages nor many alternatives deepen the stack
 * or repeat work. When no path reaches the end, the fault the furthest attempt stopped at is reported,
 * with a reason naming content that follows a request declaring no framing field.
 *
 * @param wire  the byte stream, one character per octet
 * @param index the start-line index of the same byte stream
 */
record HttpFrames(String wire, HttpIndex index) {

    private static final String BREAK = "\r\n";

    private static final String FEED = "\n";

    private static final String AFTER_UNFRAMED = "content after a request that declares neither Content-Length nor "
        + "Transfer-Encoding is neither a request line nor a status line";

    private static final String AFTER_MESSAGE = "content after a complete message is neither a request line nor a "
        + "status line";

    /**
     * Starts a reading of one byte stream.
     *
     * @param wire the byte stream, one character per octet
     */
    HttpFrames(String wire) {
        this(wire, new HttpIndex(wire));
    }

    /**
     * Reads the stream from its start.
     *
     * @return the fault of the furthest attempt when no path frames the whole stream, empty when one does
     */
    Optional<HttpFault> fault() {
        Deque<HttpNext> pending = new ArrayDeque<>(List.of(new HttpNext(0, false)));
        Set<Integer> read = new HashSet<>();
        Optional<HttpFault> furthest = Optional.empty();
        int reached = -1;
        while (reached != this.wire().length() && !pending.isEmpty()) {
            HttpNext next = pending.pop();
            reached = this.skipped(next.at());
            furthest = further(furthest, this.visit(reached, next.unframed(), pending, read));
        }
        return reached == this.wire().length() ? Optional.empty() : furthest;
    }

    private Optional<HttpFault> visit(int at, boolean unframed, Deque<HttpNext> pending, Set<Integer> read) {
        boolean fresh = at != this.wire().length() && read.add(at);
        Optional<HttpStep<HttpMessage>> message = Optional.of(at).filter(_ -> fresh)
            .map(_ -> this.message(at, unframed));
        message.flatMap(HttpStep::value).ifPresent(found -> push(found, pending));
        return message.flatMap(HttpStep::fault);
    }

    private HttpStep<HttpMessage> message(int at, boolean unframed) {
        if (!this.index().starts(at)) {
            return HttpStep.failed(at, unframed ? AFTER_UNFRAMED : AFTER_MESSAGE);
        }
        return HttpHead.read(this.wire(), at).then(head -> new HttpBody(this.wire(), head).framed());
    }

    private static void push(HttpMessage message, Deque<HttpNext> pending) {
        message.ends().reversed().forEach(end -> pending.push(new HttpNext(end, message.unframed())));
    }

    private static Optional<HttpFault> further(Optional<HttpFault> known, Optional<HttpFault> found) {
        return found.filter(fault -> known.map(previous -> fault.at() > previous.at()).orElse(true)).or(() -> known);
    }

    private int skipped(int at) {
        int next = at;
        while (this.wire().startsWith(BREAK, next) || this.wire().startsWith(FEED, next)) {
            next += (this.wire().startsWith(BREAK, next) ? BREAK : FEED).length();
        }
        return next;
    }
}
