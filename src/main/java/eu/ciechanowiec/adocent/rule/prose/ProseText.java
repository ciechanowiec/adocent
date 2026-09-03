package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The body prose of one document, line for line and column for column where it was written.
 *
 * <p>Two readings are joined here. The parse says which stretches of the sources are body prose,
 * which is how the label of an inline admonition, the marker of a list item, the separators of a
 * table row and every heading stay out of the text a prose rule matches against. The author-written
 * wording view says which characters inside those stretches a reader ever reads as wording, which is
 * how a URL, a monospaced span and an attribute reference stay out of it too. What survives both is
 * kept at the column it was written at and everything else is blanked, so a rule reports a place in
 * the sources rather than a place in a copy of them.
 *
 * @param document the parsed document to read the body prose of
 */
record ProseText(Document document) {

    /*
     * What a column carries when neither the parse nor the wording view keeps it, which is what
     * holds every surviving column at the place the document wrote it.
     */
    private static final String SPACE = " ";

    /**
     * Gives every line the document writes body prose on, masked down to that prose.
     *
     * @return the lines, in the order the document writes them
     */
    List<ProseLine> lines() {
        Map<ProseAddress, SourceLine> masked = this.masked();
        Map<ProseAddress, List<SourceSpan>> regions = this.regions();
        return this.document()
            .source()
            .lines()
            .stream()
            .map(line -> new ProseLine(line, prose(masked, regions, line)))
            .filter(line -> !line.wording().isBlank())
            .toList();
    }

    /**
     * Gives every stretch of body prose the document writes, read from where its wording starts.
     *
     * @return the stretches, in the order the document writes them
     */
    List<ProseUnit> units() {
        Map<ProseAddress, SourceLine> masked = this.masked();
        Map<ProseAddress, List<SourceSpan>> regions = this.regions();
        return this.spans()
            .stream()
            .flatMap(span -> unit(masked, regions, span).stream())
            .filter(unit -> !unit.wording().isBlank())
            .toList();
    }

    private static Optional<ProseUnit> unit(
        Map<ProseAddress, SourceLine> masked,
        Map<ProseAddress, List<SourceSpan>> regions,
        SourceSpan span
    ) {
        return Optional.ofNullable(masked.get(new ProseAddress(span.path(), span.startLine())))
            .map(line -> opening(line, kept(line, regions), span));
    }

    private static ProseUnit opening(SourceLine line, String wording, SourceSpan span) {
        return new ProseUnit(
            line,
            span.startColumn(),
            wording.substring(Math.clamp(span.startColumn() - 1, 0, wording.length()))
        );
    }

    /*
     * A line is carried as the author wrote it and masked down to its prose separately, rather than
     * carried already masked. Blanking keeps the columns of what it hides, so a masked line and the
     * line behind it agree everywhere the mask took nothing away, and a rule about words standing
     * next to each other can only tell a space the author typed from a stretch of hidden markup by
     * reading both.
     */
    private static String prose(
        Map<ProseAddress, SourceLine> masked,
        Map<ProseAddress, List<SourceSpan>> regions,
        SourceLine line
    ) {
        return Optional.ofNullable(masked.get(address(line)))
            .map(found -> kept(found, regions))
            .orElse("");
    }

    private DocumentSource wording() {
        return new AuthorWording(this.document().source()).masked();
    }

    private Map<ProseAddress, SourceLine> masked() {
        return this.wording()
            .lines()
            .stream()
            .collect(
                Collectors.toMap(ProseText::address, Function.identity(), (first, _) -> first)
            );
    }

    private Map<ProseAddress, List<SourceSpan>> regions() {
        return this.spans()
            .stream()
            .flatMap(ProseText::addressed)
            .collect(
                Collectors.groupingBy(
                    Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())
                )
            );
    }

    /**
     * Gives every paragraph of body prose once, a paragraph nested in a list item after the ones it nests in.
     *
     * @return the paragraphs, in the order the document writes them
     */
    List<Paragraph> paragraphs() {
        return this.document()
            .body()
            .paragraphs()
            .stream()
            .flatMap(ProseText::within)
            .distinct()
            .toList();
    }

    private List<SourceSpan> spans() {
        return this.paragraphs().stream().map(Paragraph::span).toList();
    }

    private static Stream<Paragraph> within(Paragraph paragraph) {
        return Stream.concat(
            Stream.of(paragraph), paragraph.continuations().stream().flatMap(ProseText::within)
        );
    }

    private static Stream<Map.Entry<ProseAddress, SourceSpan>> addressed(SourceSpan span) {
        return IntStream.rangeClosed(span.startLine(), span.endLine())
            .mapToObj(number -> Map.entry(new ProseAddress(span.path(), number), span));
    }

    private static ProseAddress address(SourceLine line) {
        return new ProseAddress(line.path(), line.number());
    }

    private static String kept(SourceLine line, Map<ProseAddress, List<SourceSpan>> regions) {
        List<SourceSpan> spans = regions.getOrDefault(address(line), List.of());
        return IntStream.rangeClosed(1, line.text().length())
            .mapToObj(column -> shown(line, column, spans))
            .collect(Collectors.joining());
    }

    private static String shown(SourceLine line, int column, Collection<SourceSpan> spans) {
        return spans.stream().anyMatch(span -> covers(span, line, column))
            ? String.valueOf(line.text().charAt(column - 1))
            : SPACE;
    }

    private static boolean covers(SourceSpan span, SourceLine line, int column) {
        int from = span.startLine() == line.number() ? span.startColumn() : 1;
        int upTo = span.endLine() == line.number() ? span.endColumn() : line.text().length();
        return column >= from && column <= upTo;
    }
}
