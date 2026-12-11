package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Where the body of one HTTP/1.1 message ends, following the framing rules of RFC 9112 section 6.
 *
 * <p>Transfer-Encoding sent with Content-Length, and Transfer-Encoding in an HTTP/1.0 message, are
 * faulty framing. A request whose transfer coding does not end in chunked cannot be framed, and one
 * with neither field has no body. A response without a length runs to the end of the stream, a
 * response to an informational status, 204 or 304 has no body, and any response may also be the
 * bodiless answer to a HEAD request, which the block cannot rule out. Empty list elements are ignored.
 * A framing field that leaves a quoted string open cannot be read with certainty, so the message is then
 * taken to run to the end of the stream and nothing after it is judged.
 *
 * @param wire the byte stream, one character per octet
 * @param head the head of the message
 */
record HttpBody(String wire, HttpHead head) {

    private static final String LENGTH = "content-length";

    private static final String CODING = "transfer-encoding";

    private static final String CHUNKED = "chunked";

    private static final int HTTP10 = 10;

    private static final int INFORMATIONAL = 199;

    private static final List<Integer> BODILESS = List.of(204, 304);

    private static final int DIGITS = 18;

    /**
     * Frames the message.
     *
     * @return the possible ends in preference order, or the fault that stops the framing
     */
    HttpStep<HttpMessage> framed() {
        boolean ambiguous = this.head().values(LENGTH).ambiguous() || this.head().values(CODING).ambiguous();
        return ambiguous ? HttpStep.done(new HttpMessage(List.of(this.wire().length()), false)) : this.decided();
    }

    private HttpStep<HttpMessage> decided() {
        boolean lengthed = this.head().values(LENGTH).present();
        boolean coded = this.head().values(CODING).present();
        Optional<Long> length = this.length();
        return this.faulty(lengthed, coded, length).<HttpStep<List<Integer>>>map(
            reason -> HttpStep.failed(this.head().start(), reason)
        ).orElseGet(
            () -> this.head().response() ? HttpStep.done(this.answers(coded, length)) : this.requested(coded, length)
        ).map(ends -> new HttpMessage(ends, !(this.head().response() || lengthed || coded)));
    }

    private Optional<MarkupSyntaxMessage> faulty(boolean lengthed, boolean coded, Optional<Long> length) {
        return Stream.of(
            Optional.of(MarkupSyntaxMessage.BOTH_LENGTHS).filter(_ -> coded && lengthed),
            Optional.of(MarkupSyntaxMessage.CODING_IN_OLD_VERSION).filter(
                _ -> coded && this.head().version() == HTTP10
            ),
            Optional.of(MarkupSyntaxMessage.LENGTH_VALUE).filter(_ -> lengthed && length.isEmpty())
        ).flatMap(Optional::stream).findFirst();
    }

    private HttpStep<List<Integer>> requested(boolean coded, Optional<Long> length) {
        if (coded) {
            return this.chunked() ? new HttpChunks(this.wire()).end(this.head().end()).map(List::of)
                : HttpStep.failed(this.head().start(), MarkupSyntaxMessage.UNCHUNKED_REQUEST);
        }
        return length.map(this::sized).orElse(Optional.of(this.head().end()))
            .map(end -> HttpStep.done(List.of(end)))
            .orElseGet(() -> HttpStep.failed(this.head().start(), MarkupSyntaxMessage.SHORT_BODY));
    }

    private List<Integer> answers(boolean coded, Optional<Long> length) {
        Optional<Integer> framed = Optional.of(this.head().status())
            .filter(code -> code > INFORMATIONAL && !BODILESS.contains(code))
            .flatMap(_ -> coded ? this.coded() : this.delimited(length));
        return Stream.concat(framed.stream(), Stream.of(this.head().end())).distinct().toList();
    }

    private Optional<Integer> delimited(Optional<Long> length) {
        return length.map(this::sized).orElse(Optional.of(this.wire().length()));
    }

    private Optional<Integer> coded() {
        return this.chunked() ? new HttpChunks(this.wire()).end(this.head().end()).value()
            : Optional.of(this.wire().length());
    }

    private Optional<Integer> sized(long length) {
        int remaining = this.wire().length() - this.head().end();
        return Optional.of(length).filter(value -> value <= remaining)
            .map(value -> this.head().end() + Math.toIntExact(value));
    }

    private boolean chunked() {
        List<String> names = this.head().values(CODING).names();
        return !names.isEmpty() && CHUNKED.equals(names.getLast());
    }

    private Optional<Long> length() {
        List<String> values = this.head().values(LENGTH).elements().stream().distinct().toList();
        return Optional.of(values).filter(single -> single.size() == 1).map(List::getFirst)
            .filter(value -> value.matches("[0-9]++"))
            .map(value -> value.length() > DIGITS ? Long.MAX_VALUE : Long.parseLong(value));
    }
}
