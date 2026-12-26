package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The content of one block read as HTTP/1.x messages, under every reading its display leaves open.
 *
 * <p>AsciiDoc stores lines with line feeds and drops trailing blank lines, while HTTP/1.1 ends its
 * lines with a carriage return and a line feed. The content is therefore framed with its lines ended
 * either way and with zero, one or two terminators appended, and a fault is reported only when no
 * reading frames. The head accepts either terminator, as RFC 9112 section 2.2 allows, so the readings
 * differ only in the body bytes a length counts. Content is split at line feeds alone, so a carriage
 * return inside a line stays where the head grammar refuses it. Content is assessed only when its
 * first nonblank line is itself an HTTP/1.0 or HTTP/1.1 request-line or status-line. A fragment, a
 * pseudo-header or a version-2 display is not a message of this grammar and is left alone. A fault is
 * placed at the content line of the line the most complete reading stopped at.
 *
 * @param text the native block content
 */
public record HttpStream(String text) {

    private static final String FEED = "\n";

    private static final String BREAK = "\r\n";

    private static final int SUFFIXES = 3;

    /**
     * Frames the content.
     *
     * @return the fault of the most complete CRLF reading when no reading frames, empty when one does
     *         or when the content does not open with a start line of HTTP major version one
     */
    public Optional<SyntaxFault> fault(Language language) {
        List<String> all = Arrays.asList(this.text().split(FEED, -1));
        int leading = Math.toIntExact(all.stream().takeWhile(String::isBlank).count());
        List<String> lines = all.subList(Math.min(leading, all.size() - 1), all.size());
        return HttpHead.opening(lines.getFirst()).flatMap(version -> framed(lines, leading, version, language));
    }

    private static Optional<SyntaxFault> framed(List<String> lines, int leading, String version, Language language) {
        String message = String.join(FEED, lines);
        List<String> wires = IntStream.range(0, SUFFIXES).boxed()
            .flatMap(suffix -> Stream.of(FEED, BREAK).map(end -> wire(message, end, suffix))).toList();
        List<Optional<HttpFault>> faults = wires.stream().map(wire -> new HttpFrames(wire).fault()).toList();
        return faults.stream().anyMatch(Optional::isEmpty) ? Optional.empty() : faults.getLast().map(
            fault -> new SyntaxFault(
                leading + Math.min(lines.size() - 1, line(wires.getLast(), fault.at())),
                WordingCatalog.carried().formatted(
                    MarkupSyntaxMessage.HTTP_UNFRAMED, language, version,
                    WordingCatalog.carried().text(fault.reason(), language)
                )
            )
        );
    }

    private static int line(String wire, int at) {
        return Math.toIntExact(wire.substring(0, at).chars().filter(character -> character == '\n').count());
    }

    private static String wire(String message, String end, int suffix) {
        String bytes = message.replace(FEED, end) + end.repeat(suffix);
        return new String(bytes.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
    }
}
