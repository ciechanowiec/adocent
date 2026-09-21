package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The section one document writes its bibliography in, found from the anchor that marks it.
 *
 * <p>The writing guideline gives the bibliography one place in a document: the last section, titled
 * {@code Sources}, with the bibliography anchor written on the line above its heading. Reading the
 * entries from that place rather than from the shape of an entry line is what keeps an ordinary
 * numbered item apart from a bibliography entry, because an item that opens with an anchor and
 * repeats the anchor's reference text as its own opening words is a shape body prose writes too.
 *
 * <p>The reading skips what the document does not write as its own markup: a verbatim block, which
 * is where the guideline shows the very markup a bibliography rule objects to, a comment, and a
 * preprocessor directive. The last of those is what keeps the bibliography apart from the HTML
 * footer written under it, which is the one thing the guideline lets follow the sources and which
 * a reading that stopped only at the end of the file would take for entries of them.
 *
 * @param source the expanded sources to read the bibliography section of
 */
public record SourcesSection(DocumentSource source) {

    /**
     * The anchor that marks the bibliography section.
     */
    public static final String ANCHOR = "[[sources]]";

    private static final Pattern HEADING = Pattern.compile("^(=+)\\s+(\\S.*)$");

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
        return this.anchorIn(this.writtenPositions()).map(this.source()::at);
    }

    /**
     * Gives the heading the bibliography anchor marks.
     *
     * @return the first written heading after the anchor
     */
    public Optional<SourceLine> heading() {
        return this.headingPosition().map(this.source()::at);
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
            )
            .orElseGet(List::of);
    }

    /**
     * Gives the written lines after the bibliography heading in expanded-document order.
     *
     * @return the section's following markup, retaining each line's original location
     */
    public List<SourceLine> following() {
        return this.followingPositions().stream().map(this.source()::at).toList();
    }

    /**
     * Retains encounter positions for source items even when an include repeats an original span.
     *
     * @return the one-based expanded positions of following outer markup
     */
    public List<Integer> followingPositions() {
        List<Integer> written = this.writtenPositions();
        return this.headingIn(written)
            .map(heading -> written.stream().filter(number -> number > heading).toList())
            .orElseGet(List::of);
    }

    /**
     * Gives the heading's expanded position, independently of its original file-local line number.
     *
     * @return the one-based expanded position, when a bibliography heading is recognized
     */
    Optional<Integer> headingPosition() {
        return this.headingIn(this.writtenPositions());
    }

    private List<Integer> writtenPositions() {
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

    private Optional<Integer> headingIn(Collection<Integer> written) {
        return this.anchorIn(written)
            .flatMap(
                anchor -> written.stream().filter(number -> number > anchor)
                    .filter(number -> title(this.source().at(number)).isPresent()).findFirst()
            );
    }
}
