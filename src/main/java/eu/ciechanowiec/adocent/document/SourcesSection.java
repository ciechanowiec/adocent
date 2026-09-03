package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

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

    private static final String COMMENT = "//";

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
        Set<Integer> verbatim = new VerbatimRegions(this.source()).lines();
        return this.source()
            .lines()
            .stream()
            .filter(line -> !verbatim.contains(line.number()))
            .filter(line -> !line.text().stripLeading().startsWith(COMMENT))
            .filter(line -> new WrittenLine(line).written())
            .toList();
    }

    /**
     * Gives the line the bibliography anchor is written on.
     *
     * @return that line, or nothing when the document marks no bibliography
     */
    public Optional<SourceLine> anchor() {
        return anchorIn(this.written());
    }

    /**
     * Gives the heading the bibliography anchor marks.
     *
     * @return the first non-blank line under the anchor, when that line is a heading
     */
    public Optional<SourceLine> heading() {
        return headingIn(this.written());
    }

    /**
     * Gives the lines that stand between the bibliography anchor and its heading.
     *
     * @return the non-blank lines the anchor is detached from its heading by
     */
    public List<SourceLine> detached() {
        List<SourceLine> written = this.written();
        return anchorIn(written)
            .map(anchor -> after(written, anchor.number()))
            .orElseGet(List::of)
            .stream()
            .takeWhile(line -> !titled(line))
            .toList();
    }

    /*
     * Every question about the section is answered off one reading of the written lines, because
     * reading them costs a pass over the whole document and the questions are asked of every
     * document by more than one rule. The reading is taken once by the public method that was asked
     * and handed down, so that a question asked in terms of another never reads the document twice.
     */
    private static Optional<SourceLine> anchorIn(Collection<SourceLine> written) {
        return written.stream().filter(line -> ANCHOR.equals(line.text().strip())).findFirst();
    }

    private static Optional<SourceLine> headingIn(Collection<SourceLine> written) {
        return anchorIn(written)
            .flatMap(anchor -> after(written, anchor.number()).stream().filter(SourcesSection::titled).findFirst());
    }

    private static List<SourceLine> after(Collection<SourceLine> written, int number) {
        return written.stream()
            .filter(line -> line.number() > number)
            .filter(line -> !line.text().isBlank())
            .toList();
    }

    private static boolean titled(SourceLine line) {
        return title(line).isPresent();
    }
}
