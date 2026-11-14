package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceRecord;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The bibliography section, identified by its canonical marker or explicit source records.
 *
 * <p>The writing guideline gives the bibliography one place in a document: the last section before
 * the section about the document, titled {@code Sources}, with the bibliography anchor written on the
 * line above its heading. Reading the
 * entries from that place rather than from the shape of an entry line is what keeps an ordinary
 * numbered item apart from a bibliography entry, because an item that opens with an anchor and
 * repeats the anchor's reference text as its own opening words is a shape body prose writes too.
 * An explicit native source-fields record also establishes bibliography evidence independently of
 * its item declaration and fields. Source-only recovery instead requires the consecutive declaration,
 * role and first Title field. A heading or numbered declaration alone supplies no such evidence.
 *
 * <p>The reading skips what the document does not write as its own markup: a verbatim block, which
 * is where the guideline shows the very markup a bibliography rule objects to, a comment, and a
 * preprocessor directive. The last of those is what keeps the bibliography apart from the HTML
 * footer written at the end of the document, which a reading that stopped only at the end of the
 * file would take for entries of the sources.
 *
 * @param source    the expanded sources to read the bibliography section of
 * @param ownership native records, absent for a source-only reading
 */
public record SourcesSection(DocumentSource source, Optional<List<SourceRecord>> ownership) {

    /**
     * The anchor that marks the bibliography section.
     */
    public static final String ANCHOR = "[[sources]]";

    private static final Pattern HEADING = Pattern.compile("^(=+)\\s+(\\S.*)$");

    private static final int TITLE_OFFSET = 2;

    /**
     * Keeps assessed source-record occurrences immutable.
     */
    public SourcesSection {
        ownership = ownership.map(List::copyOf);
    }

    /**
     * Retains source-only section reading.
     *
     * @param source the expanded document
     */
    public SourcesSection(DocumentSource source) {
        this(source, Optional.empty());
    }

    /**
     * Includes explicit records discovered by the document's existing parse.
     *
     * @param parsed the assembled document and its native facts
     */
    public SourcesSection(ParsedDocument parsed) {
        this(parsed.document().source(), Optional.of(parsed.facts().sourceRecords()));
    }

    /**
     * Reads the title a heading line is written with.
     *
     * @param line the line to read
     * @return the title, or nothing when the line is not a heading
     */
    public static Optional<String> title(SourceLine line) {
        return HEADING.matcher(line.text().strip()).results().map(match -> match.group(2).strip()).findFirst();
    }

    /**
     * Gives every line the document writes as markup of its own.
     *
     * @return the lines outside a verbatim block that are neither comments nor directives
     */
    public List<SourceLine> written() {
        return this.writtenPositions().stream().map(this.source()::at).toList();
    }

    /**
     * Gives the line the bibliography anchor is written on.
     *
     * @return that line, or nothing when the document marks no bibliography
     */
    public Optional<SourceLine> anchor() {
        return this.anchorPosition().map(this.source()::at);
    }

    /**
     * Gives the expanded occurrence owned by the bibliography marker diagnostic.
     *
     * @return the canonical marker's position, without conflating repeated original locations
     */
    public Optional<Integer> anchorPosition() {
        return this.anchorIn(this.writtenPositions());
    }

    /**
     * Gives the heading marked by the bibliography anchor or corroborated by explicit records.
     *
     * @return the heading before the first source record, when established
     */
    public Optional<SourceLine> heading() {
        return this.headingIn(this.writtenPositions()).map(this.source()::at);
    }

    /**
     * Gives the lines that stand between the bibliography anchor and its heading.
     *
     * @return every intervening raw expanded line, including blank lines and comments
     */
    public List<SourceLine> detached() {
        List<Integer> written = this.writtenPositions();
        return this.anchorIn(written)
            .flatMap(
                anchor -> this.headingIn(written).map(heading -> this.source().lines().subList(anchor, heading - 1))
            ).orElseGet(List::of);
    }

    /**
     * Gives written lines following the established bibliography start in expanded-document order.
     *
     * @return following markup, including later sections, retaining each line's original location
     */
    public List<SourceLine> following() {
        return this.followingPositions().stream().map(this.source()::at).toList();
    }

    /**
     * Gives written lines preceding the established bibliography start in expanded-document order.
     *
     * @return earlier markup, retaining each line's original location
     */
    public List<SourceLine> preceding() {
        List<Integer> written = this.writtenPositions();
        return this.anchorIn(written)
            .or(() -> this.headingIn(written))
            .or(() -> this.recordsIn(written).stream().findFirst())
            .map(start -> written.stream().filter(number -> number < start).map(this.source()::at).toList())
            .orElseGet(List::of);
    }

    /**
     * Retains encounter positions for source items even when an include repeats an original span.
     *
     * @return the one-based expanded positions of following outer markup
     */
    public List<Integer> followingPositions() {
        List<Integer> written = this.writtenPositions();
        return this.headingIn(written)
            .or(() -> this.anchorIn(written))
            .or(() -> this.recordsIn(written).stream().findFirst().map(position -> position - 1))
            .map(start -> written.stream().filter(number -> number > start).toList())
            .orElseGet(List::of);
    }

    /**
     * Gives a missing marker's diagnostic location without manufacturing a resolving anchor.
     *
     * @return the malformed marker, corroborated heading or first explicit record
     */
    public Optional<SourceLine> unmarked() {
        List<Integer> written = this.writtenPositions();
        if (this.anchorIn(written).isPresent()) {
            return Optional.empty();
        }
        return this.headingIn(written).map(this::markerPosition)
            .or(() -> this.recordsIn(written).stream().findFirst()).map(this.source()::at);
    }

    /**
     * Gives candidate positions, restricting recovery to explicit records before the next heading.
     *
     * @return the positions whose declarations may supply bibliography items
     */
    List<Integer> itemPositions() {
        List<Integer> written = this.writtenPositions();
        Optional<Integer> anchor = this.anchorIn(written);
        Optional<Integer> heading = this.headingIn(written);
        if (anchor.isPresent() && heading.isPresent()) {
            return written.stream().filter(position -> position > heading.orElseThrow())
                .takeWhile(position -> title(this.source().at(position)).isEmpty()).toList();
        }
        List<Integer> records = this.recordsIn(written);
        return anchor.or(() -> heading).or(() -> records.stream().findFirst().map(position -> position - 1))
            .map(
                start -> written.stream().filter(position -> position > start)
                    .takeWhile(position -> title(this.source().at(position)).isEmpty())
                    .filter(records::contains).toList()
            ).orElseGet(List::of);
    }

    /**
     * Gives outer markup positions without conflating repeated original locations.
     *
     * @return expanded positions outside displayed and quoted contexts
     */
    List<Integer> writtenPositions() {
        List<SourceContext> contexts = new SourceContexts(this.source()).lines();
        Set<Integer> quotations = new QuotationLines(this.source()).lines();
        return IntStream.rangeClosed(1, this.source().count())
            .filter(number -> contexts.get(number - 1).outer() && !quotations.contains(number))
            .filter(number -> new WrittenLine(this.source().at(number)).written())
            .boxed()
            .toList();
    }

    /*
     * Every question about the section is answered off one reading of the written lines, because
     * reading them costs a pass over the whole document and the questions are asked of every
     * document by more than one rule. The reading is taken once by the public method that was asked
     * and handed down, so that a question asked in terms of another never reads the document twice.
     */
    private Optional<Integer> anchorIn(Collection<Integer> written) {
        return written.stream().filter(number -> ANCHOR.equals(this.source().at(number).text().strip())).findFirst();
    }

    private Optional<Integer> headingIn(List<Integer> written) {
        List<Integer> records = this.recordsIn(written);
        Optional<Integer> anchor = this.anchorIn(written);
        if (anchor.isPresent()) {
            return written.stream().filter(number -> number > anchor.orElseThrow())
                .takeWhile(number -> !records.contains(number))
                .filter(number -> title(this.source().at(number)).isPresent()).findFirst();
        }
        return records.stream().findFirst().flatMap(
            first -> written.reversed().stream().filter(number -> number < first)
                .filter(number -> title(this.source().at(number)).isPresent()).findFirst()
                .filter(number -> title(this.source().at(number)).filter(SourcesSection::bibliographic).isPresent())
        );
    }

    private static boolean bibliographic(String title) {
        return WordingCatalog.carried().find(List.of(MarkerWording.SOURCES), title).isPresent();
    }

    private List<Integer> recordsIn(List<Integer> written) {
        Set<Integer> outer = Set.copyOf(written);
        Stream<Integer> writtenRecords = written.stream()
            .filter(position -> outer.contains(position + 1) && outer.contains(position + TITLE_OFFSET))
            .filter(position -> BibliographyItem.at(this.source(), position).isPresent())
            .filter(position -> EntryBlock.STYLE.equals(this.source().at(position + 1).text().strip()))
            .filter(
                position -> EntryBlock.field(this.source().at(position + TITLE_OFFSET))
                    .filter(field -> field.name().filter(CommonField.TITLE::equals).isPresent()).isPresent()
            );
        return Stream.concat(
            writtenRecords, this.ownership().stream().flatMap(List::stream).map(SourceRecord::position)
        ).distinct().sorted().toList();
    }

    /**
     * Finds explicit records outside the canonical section without moving its identity.
     *
     * @return record positions before its heading or after the next heading
     */
    public List<Integer> misplaced() {
        List<Integer> written = this.writtenPositions();
        Optional<Integer> heading = this.anchorIn(written).flatMap(_ -> this.headingIn(written));
        return heading.stream().flatMap(
            start -> {
                int end = written.stream().filter(number -> number > start)
                    .filter(number -> title(this.source().at(number)).isPresent()).findFirst()
                    .orElse(this.source().count() + 1);
                return this.recordsIn(written).stream().filter(position -> position <= start || position >= end);
            }
        ).toList();
    }

    private int markerPosition(int heading) {
        int previous = heading - 1;
        return previous > 0 && this.source().at(previous).text().strip().startsWith("[[")
            && !new AnchorDeclarations(this.source().at(previous)).all().isEmpty() ? previous : heading;
    }
}
