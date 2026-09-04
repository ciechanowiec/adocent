package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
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
 * <p>The prose of a document is read once for the lifetime of the process and kept under the
 * document it was read from, because more than thirty rules read the same prose and reading it is
 * a pass over every column of every line. The document is a value, so a document read twice is
 * remembered under the same key, and a lint run holds one document.
 *
 * @param document the parsed document to read the body prose of
 */
record ProseText(Document document) {

    /*
     * What a column carries when neither the parse nor the wording view keeps it, which is what
     * holds every surviving column at the place the document wrote it.
     */
    private static final char BLANK = ' ';

    private static final Map<Document, Prose> READ = new ConcurrentHashMap<>();

    /**
     * Gives every line the document writes body prose on, masked down to that prose.
     *
     * @return the lines, in the order the document writes them
     */
    List<ProseLine> lines() {
        return this.remembered().lines();
    }

    /**
     * Gives every stretch of body prose the document writes, read from where its wording starts.
     *
     * @return the stretches, in the order the document writes them
     */
    List<ProseUnit> units() {
        return this.remembered().units();
    }

    /**
     * Gives every paragraph of body prose once, a paragraph nested in a list item after the ones it nests in.
     *
     * @return the paragraphs, in the order the document writes them
     */
    List<Paragraph> paragraphs() {
        return this.remembered().paragraphs();
    }

    private Prose remembered() {
        return READ.computeIfAbsent(this.document(), ProseText::read);
    }

    private static Prose read(Document document) {
        List<Paragraph> paragraphs = paragraphsOf(document);
        List<SourceSpan> spans = paragraphs.stream().map(Paragraph::span).toList();
        Map<ProseAddress, SourceLine> masked = maskedIn(document.source());
        Map<ProseAddress, List<SourceSpan>> regions = regionsOf(spans);
        return new Prose(linesOf(document.source(), masked, regions), unitsOf(spans, masked, regions), paragraphs);
    }

    private static List<ProseLine> linesOf(
        DocumentSource source,
        Map<ProseAddress, SourceLine> masked,
        Map<ProseAddress, List<SourceSpan>> regions
    ) {
        return source
            .lines()
            .stream()
            .map(line -> new ProseLine(line, prose(masked, regions, line)))
            .filter(line -> !line.wording().isBlank())
            .toList();
    }

    private static List<ProseUnit> unitsOf(
        List<SourceSpan> spans,
        Map<ProseAddress, SourceLine> masked,
        Map<ProseAddress, List<SourceSpan>> regions
    ) {
        return spans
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

    private static Map<ProseAddress, SourceLine> maskedIn(DocumentSource source) {
        return new AuthorWording(source)
            .masked()
            .lines()
            .stream()
            .collect(
                Collectors.toMap(ProseText::address, Function.identity(), (first, _) -> first)
            );
    }

    private static Map<ProseAddress, List<SourceSpan>> regionsOf(List<SourceSpan> spans) {
        return spans
            .stream()
            .flatMap(ProseText::addressed)
            .collect(
                Collectors.groupingBy(
                    Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())
                )
            );
    }

    private static List<Paragraph> paragraphsOf(Document document) {
        return document
            .body()
            .paragraphs()
            .stream()
            .flatMap(ProseText::within)
            .distinct()
            .toList();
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

    /*
     * Every column starts blank and the columns a stretch of prose covers are copied in over the
     * blanks, so a column is kept when any stretch covers it. A stretch covers a line it opens on
     * from the column it opens at, a line it closes on up to the column it closes at, and a line in
     * between whole. The columns are held inside the line rather than trusted, because a stretch may
     * close at a column the line does not reach.
     */
    private static String kept(SourceLine line, Map<ProseAddress, List<SourceSpan>> regions) {
        char[] shown = new char[line.text().length()];
        Arrays.fill(shown, BLANK);
        for (SourceSpan span : regions.getOrDefault(address(line), List.of())) {
            copied(shown, line, span);
        }
        return new String(shown);
    }

    private static void copied(char[] shown, SourceLine line, SourceSpan span) {
        String text = line.text();
        int from = Math.max(first(span, line), 1);
        int upTo = Math.min(last(span, line), text.length());
        if (from <= upTo) {
            text.getChars(from - 1, upTo, shown, from - 1);
        }
    }

    private static int first(SourceSpan span, SourceLine line) {
        return span.startLine() == line.number() ? span.startColumn() : 1;
    }

    private static int last(SourceSpan span, SourceLine line) {
        return span.endLine() == line.number() ? span.endColumn() : line.text().length();
    }

    /*
     * The three readings of one document, made together because the lines and the stretches are
     * read off the same masked lines and the same regions of prose.
     */
    private record Prose(List<ProseLine> lines, List<ProseUnit> units, List<Paragraph> paragraphs) {
    }
}
