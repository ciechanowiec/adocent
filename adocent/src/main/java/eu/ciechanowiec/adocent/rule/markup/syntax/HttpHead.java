package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The start line and header section of one HTTP/1.1 message, read by the RFC 9112 grammar.
 *
 * <p>The request method is any token rather than a registered name, the request target is visible
 * ASCII without spaces, and each component is separated by exactly one space. A status line may end
 * right after its code: its space before an empty reason phrase is trailing whitespace, which AsciiDoc
 * cannot hold, so its absence is the display convention rather than a fault. A field line is a token,
 * a colon with nothing before it, and a value of visible characters, obsolete text and inner
 * whitespace. A line starting with whitespace is obsolete line folding, which a sender must not send.
 * Field lines are read one after another and scanned rather than matched by backtracking patterns.
 *
 * @param start    the offset of the start line
 * @param end      the offset right after the empty line that ends the header section
 * @param version  the protocol version as ten times the major digit plus the minor one
 * @param response whether the message is a response
 * @param status   the status code of a response, zero for a request
 * @param fields   the field lines in order, each name lowercased
 */
record HttpHead(int start, int end, int version, boolean response, int status, List<HttpField> fields) {

    private static final String VERSION = "HTTP/([0-9])\\.([0-9])";

    private static final Pattern REQUEST = Pattern.compile(
        "^[!#$%&'*+.^_`|~0-9A-Za-z-]++ [\\x21-\\x7E]++ " + VERSION + "$"
    );

    private static final Pattern STATUS = Pattern.compile(
        "^" + VERSION + " ([0-9]{3})(?: [\\t\\x20-\\x7E\\x80-\\xFF]*+)?$"
    );

    private static final String RESPONSE = "HTTP/";

    private static final List<String> OPENING = List.of("HTTP/1.0", "HTTP/1.1");

    private static final int MAJOR = 10;

    private static final int CODE = 3;

    /**
     * Copies the field lines so that the head stays the one that was read.
     */
    HttpHead {
        fields = List.copyOf(fields);
    }

    /**
     * Gives the version a line opens a message of, when it opens an HTTP/1.0 or HTTP/1.1 message.
     *
     * @param line the line to read
     * @return the version as written, empty when the line is not such a start line
     */
    static Optional<String> opening(String line) {
        return Stream.of(REQUEST, STATUS).map(pattern -> pattern.matcher(line)).filter(Matcher::matches).findFirst()
            .map(matched -> RESPONSE + matched.group(1) + "." + matched.group(2)).filter(OPENING::contains);
    }

    /**
     * Reads the head of the message whose start line begins at an offset.
     *
     * @param wire the byte stream, one character per octet
     * @param at   the offset of a start line, which {@link HttpIndex#starts(int)} confirmed
     * @return the head, or the fault that stops its header section
     */
    static HttpStep<HttpHead> read(String wire, int at) {
        boolean response = wire.startsWith(RESPONSE, at);
        HttpLine start = HttpLine.at(wire, at).orElseThrow();
        Matcher matched = grammar(response).matcher(start.text());
        boolean valid = matched.matches();
        int version = valid ? Integer.parseInt(matched.group(1)) * MAJOR + Integer.parseInt(matched.group(2)) : 0;
        int status = valid && response ? Integer.parseInt(matched.group(CODE)) : 0;
        return fields(wire, start.next()).map(
            section -> new HttpHead(at, section.next(), version, response, status, section.fields())
        );
    }

    /**
     * Reads field lines up to and including the empty line that ends them.
     *
     * @param wire the byte stream, one character per octet
     * @param at   the offset of the first field line
     * @return the fields with the offset after the empty line, or the fault that stops them
     */
    static HttpStep<HttpFields> fields(String wire, int at) {
        List<HttpField> read = new ArrayList<>();
        HttpStep<HttpLine> line = HttpLine.required(wire, at, MarkupSyntaxMessage.UNENDED_HEADER);
        while (line.value().filter(HttpLine::filled).isPresent()) {
            HttpLine current = line.value().orElseThrow();
            HttpStep<HttpField> field = field(current);
            field.value().ifPresent(read::add);
            line = field.then(_ -> HttpLine.required(wire, current.next(), MarkupSyntaxMessage.UNENDED_HEADER));
        }
        return line.map(empty -> new HttpFields(empty.next(), read));
    }

    /**
     * Gives every value of one field, in the order the field lines carry them.
     *
     * @param name the lowercase field name
     * @return the values, empty when the field is absent
     */
    HttpList values(String name) {
        return new HttpList(
            this.fields().stream().filter(field -> field.name().equals(name)).map(HttpField::value).toList()
        );
    }

    private static Pattern grammar(boolean response) {
        return response ? STATUS : REQUEST;
    }

    private static HttpStep<HttpField> field(HttpLine line) {
        String text = line.text();
        if (HttpText.folded(text)) {
            return HttpStep.failed(line.start(), MarkupSyntaxMessage.FOLDED_FIELD);
        }
        int colon = text.indexOf(':');
        String name = text.substring(0, Math.max(0, colon));
        String value = HttpText.trimmed(text.substring(colon + 1));
        return Optional.of(value).filter(_ -> HttpText.token(name) && HttpText.value(value))
            .map(valid -> HttpStep.done(new HttpField(name.toLowerCase(Locale.ROOT), valid)))
            .orElseGet(() -> HttpStep.failed(line.start(), MarkupSyntaxMessage.MALFORMED_FIELD));
    }
}
