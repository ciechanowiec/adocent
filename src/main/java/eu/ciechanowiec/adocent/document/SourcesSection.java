package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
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
        return this.written().stream().filter(line -> ANCHOR.equals(line.text().strip())).findFirst();
    }

    /**
     * Gives the heading the bibliography anchor marks.
     *
     * @return the first non-blank line under the anchor, when that line is a heading
     */
    public Optional<SourceLine> heading() {
        return this.anchor()
            .flatMap(anchor -> this.after(anchor.number()).stream().filter(SourcesSection::titled).findFirst());
    }

    /**
     * Gives the lines that stand between the bibliography anchor and its heading.
     *
     * @return the non-blank lines the anchor is detached from its heading by
     */
    public List<SourceLine> detached() {
        return this.anchor()
            .map(anchor -> this.after(anchor.number()))
            .orElseGet(List::of)
            .stream()
            .takeWhile(line -> !titled(line))
            .toList();
    }

    /**
     * Says whether the bibliography section is written over one line of the document.
     *
     * @param number the one-based number of the line to ask about
     * @return whether that line stands under the heading the bibliography anchor marks
     */
    public boolean holds(int number) {
        return this.heading().filter(heading -> heading.number() < number).isPresent();
    }

    /**
     * Gives the non-blank lines written after one line of the document.
     *
     * @param number the one-based number of the line to read on from
     * @return those lines, in the order they are written
     */
    public List<SourceLine> after(int number) {
        return this.written()
            .stream()
            .filter(line -> line.number() > number)
            .filter(line -> !line.text().isBlank())
            .toList();
    }

    private static boolean titled(SourceLine line) {
        return title(line).isPresent();
    }
}
