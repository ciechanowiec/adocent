package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A chunked message body of RFC 9112 section 7.1: sized chunks, a last chunk and a trailer section.
 *
 * <p>The chunks are read one after another. A size is bounded by its value rather than by how many
 * digits spell it, so leading zeros are accepted, and a size larger than the rest of the stream cannot
 * be satisfied.
 *
 * @param wire the byte stream, one character per octet
 */
record HttpChunks(String wire) {

    private static final Pattern SIZE = Pattern.compile("^([0-9A-Fa-f]++)[ \\t]*+(?:;.*+)?$");

    private static final Pattern ZEROS = Pattern.compile("^0++(?=.)");

    private static final int HEX = 16;

    private static final int DIGITS = 15;

    private static final String FEED = "\n";

    private static final String BREAK = "\r\n";

    private static final MarkupSyntaxMessage MALFORMED = MarkupSyntaxMessage.CHUNK_SIZE;

    /**
     * Finds where the chunked body starting at an offset ends.
     *
     * @param at the offset of the first chunk-size line
     * @return the offset after the trailer section, or the fault that stops the chunks
     */
    HttpStep<Integer> end(int at) {
        HttpStep<HttpChunk> chunk = this.chunk(at);
        while (chunk.value().filter(read -> read.size() > 0).isPresent()) {
            chunk = this.chunk(chunk.value().orElseThrow().after());
        }
        return chunk.then(last -> HttpHead.fields(this.wire(), last.data()).map(HttpFields::next));
    }

    private HttpStep<HttpChunk> chunk(int at) {
        return HttpLine.required(this.wire(), at, MALFORMED).then(
            line -> Optional.of(SIZE.matcher(line.text())).filter(Matcher::matches)
                .map(size -> this.sized(line, size(size.group(1))))
                .orElseGet(() -> HttpStep.failed(at, MALFORMED))
        );
    }

    private HttpStep<HttpChunk> sized(HttpLine line, long size) {
        return size == 0 ? HttpStep.done(new HttpChunk(0, line.next(), line.next()))
            : this.after(line.next(), size).map(after -> HttpStep.done(new HttpChunk(size, line.next(), after)))
                .orElseGet(() -> HttpStep.failed(line.start(), MarkupSyntaxMessage.CHUNK_DATA));
    }

    private Optional<Integer> after(int data, long length) {
        int remaining = this.wire().length() - data;
        return Optional.of(length).filter(value -> value <= remaining).map(value -> data + Math.toIntExact(value))
            .flatMap(
                close -> this.wire().startsWith(BREAK, close) ? Optional.of(close + BREAK.length())
                    : Optional.of(close + FEED.length()).filter(_ -> this.wire().startsWith(FEED, close))
            );
    }

    private static long size(String digits) {
        String significant = ZEROS.matcher(digits).replaceFirst("");
        return significant.length() > DIGITS ? Long.MAX_VALUE : Long.parseLong(significant, HEX);
    }
}
