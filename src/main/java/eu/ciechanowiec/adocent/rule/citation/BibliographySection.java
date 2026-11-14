package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.BibliographyItems;
import eu.ciechanowiec.adocent.document.EntryBlock;
import eu.ciechanowiec.adocent.document.SourcesSection;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The bibliography of one document as the markup that writes it.
 *
 * <p>The bibliography is found from its anchor or explicit source records rather than the parsed tree,
 * because most of what this reading is asked about is what the markup fails to be: an anchor with no
 * heading under it, a heading standing anywhere but directly before the section about the document, a
 * line inside the section that is neither an entry nor a field. None of that survives parsing.
 *
 * <p>Where the bibliography is written is read once, by the section reading the whole document model
 * rests on, so a rule and the entries it judges never disagree about which lines the bibliography
 * reaches. What that reading skips is what the document does not write as its own markup: a verbatim
 * block, which is where the guideline shows the very markup this rule objects to, and a comment. The
 * author wording view is not used, because it blanks the bibliography itself, which is exactly what
 * has to be read here.
 *
 * @param parsed the assembled document to read the bibliography of
 */
record BibliographySection(ParsedDocument parsed) {

    /**
     * The native attribute the guideline forbids the bibliography to be marked with.
     */
    static final String ATTRIBUTE = "[bibliography]";

    private static final Pattern TRIPLE = Pattern.compile("\\[\\[\\[[^\\[\\]]+]]]");

    private DocumentSource source() {
        return this.document().source();
    }

    /**
     * Gives every line the document writes as markup of its own.
     *
     * @return the lines outside a verbatim block that are not comments
     */
    List<SourceLine> written() {
        return new SourcesSection(this.parsed()).written();
    }

    /**
     * Gives the line the bibliography anchor is written on.
     *
     * @return that line, or nothing when the document marks no bibliography
     */
    Optional<SourceLine> anchor() {
        return new SourcesSection(this.parsed()).anchor();
    }

    /**
     * Gives the location of explicit source records whose canonical section marker is absent.
     *
     * @return the malformed marker, corroborated heading or first explicit record
     */
    Optional<SourceLine> unmarked() {
        return new SourcesSection(this.parsed()).unmarked();
    }

    /**
     * Gives the heading the bibliography anchor marks.
     *
     * @return the first written heading after the anchor
     */
    Optional<SourceLine> heading() {
        return new SourcesSection(this.parsed()).heading();
    }

    /**
     * Gives the lines that stand between the bibliography anchor and its heading.
     *
     * @return every raw line the anchor is detached from its heading by
     */
    List<SourceLine> detached() {
        return new SourcesSection(this.parsed()).detached();
    }

    /**
     * Gives the headings written before the bibliography.
     *
     * @return those headings, in the order they are written
     */
    List<SourceLine> earlier() {
        return new SourcesSection(this.parsed()).preceding()
            .stream()
            .filter(BibliographySection::titled)
            .toList();
    }

    /**
     * Gives the headings written after the bibliography, where the guideline leaves room only for the
     * section about the document.
     *
     * @return those headings, in the order they are written
     */
    List<SourceLine> trailing() {
        return new SourcesSection(this.parsed()).following()
            .stream()
            .filter(BibliographySection::titled)
            .toList();
    }

    /**
     * Gives the lines inside the bibliography that are neither an entry nor a field of one.
     *
     * <p>The bibliography ends at the next heading, so the lines of a section written after it, such
     * as the section about the document, are that section's own.
     *
     * @return those lines, in the order they are written
     */
    List<SourceLine> foreign() {
        Set<Integer> owned = new BibliographyItems(this.parsed()).all().stream()
            .flatMap(item -> Stream.concat(Stream.of(item.position()), item.block().fieldLines().stream()))
            .collect(Collectors.toUnmodifiableSet());
        Set<Integer> metadata = this.parsed().facts().sourceRecords().stream()
            .flatMap(
                sourceRecord -> Stream.concat(
                    Stream.of(sourceRecord.position()), sourceRecord.fields().stream()
                        .flatMap(fields -> fields.metadataLines().stream())
                )
            ).collect(Collectors.toUnmodifiableSet());
        return new SourcesSection(this.parsed()).followingPositions()
            .stream()
            .takeWhile(position -> title(this.source().at(position)).isEmpty())
            .filter(position -> Stream.of(owned, metadata).noneMatch(known -> known.contains(position)))
            .map(this.source()::at)
            .filter(line -> !(TRIPLE.matcher(line.text()).find() || decoration(line)))
            .toList();
    }

    private static boolean decoration(SourceLine line) {
        return EntryBlock.continuing(line) && EntryBlock.field(line).isEmpty();
    }

    /**
     * Gives every line the document writes an attribute or an anchor the guideline forbids on.
     *
     * <p>A triple-bracket anchor inside inline passthrough is printed as it stands rather than
     * registered, so a protected example such as {@code `+[[[id]]]+`} names the syntax without using
     * it. An anchor outside passthrough registers even inside a monospaced span and stays forbidden.
     *
     * @return the lines carrying the native bibliography attribute or a triple-bracket anchor
     */
    List<SourceLine> forbidden() {
        return this.written()
            .stream()
            .filter(
                line -> ATTRIBUTE.equals(line.text().strip())
                    || TRIPLE.matcher(AnchorDeclarations.withoutPassthrough(line.text())).find()
            ).toList();
    }

    /**
     * Reads the title a heading line is written with.
     *
     * @param line the line to read
     * @return the title, or nothing when the line is not a heading
     */
    static Optional<String> title(SourceLine line) {
        return SourcesSection.title(line);
    }

    private static boolean titled(SourceLine line) {
        return title(line).isPresent();
    }

    private Document document() {
        return this.parsed().document();
    }
}
