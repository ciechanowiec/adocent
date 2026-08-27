package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.EntryBlock;
import eu.ciechanowiec.adocent.document.VerbatimRegions;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The bibliography of one document as the markup that writes it.
 *
 * <p>The bibliography is found from the anchor that marks it rather than from the parsed tree,
 * because most of what this reading is asked about is what the markup fails to be: an anchor with no
 * heading under it, a heading that is not the last one, a line inside the section that is neither an
 * entry nor a field. None of that survives parsing.
 *
 * <p>The reading skips what the document does not write as its own markup: a verbatim block, which
 * is where the guideline shows the very markup this rule objects to, and a comment. The author
 * wording view is not used, because it blanks the bibliography itself, which is exactly what has to
 * be read here.
 *
 * @param source the expanded sources to read the bibliography of
 */
record BibliographySection(DocumentSource source) {

    /**
     * The anchor that marks the bibliography section.
     */
    static final String ANCHOR = "[[sources]]";

    /**
     * The native attribute the guideline forbids the bibliography to be marked with.
     */
    static final String ATTRIBUTE = "[bibliography]";

    private static final Pattern HEADING = Pattern.compile("^(=+)\\s+(\\S.*)$");

    private static final Pattern TRIPLE = Pattern.compile("\\[\\[\\[[^\\[\\]]+]]]");

    private static final Pattern ITEM = Pattern.compile("^\\.\\s*\\[\\[.*]]");

    private static final String COMMENT = "//";

    /**
     * Gives every line the document writes as markup of its own.
     *
     * @return the lines outside a verbatim block that are not comments
     */
    List<SourceLine> written() {
        Set<Integer> verbatim = new VerbatimRegions(this.source()).lines();
        return this.source()
            .lines()
            .stream()
            .filter(line -> !verbatim.contains(line.number()))
            .filter(line -> !line.text().stripLeading().startsWith(COMMENT))
            .toList();
    }

    /**
     * Gives the line the bibliography anchor is written on.
     *
     * @return that line, or nothing when the document marks no bibliography
     */
    Optional<SourceLine> anchor() {
        return this.written().stream().filter(line -> ANCHOR.equals(line.text().strip())).findFirst();
    }

    /**
     * Gives the heading the bibliography anchor marks.
     *
     * @return the first non-blank line under the anchor, when that line is a heading
     */
    Optional<SourceLine> heading() {
        return this.anchor()
            .flatMap(anchor -> this.after(anchor.number()).stream().filter(BibliographySection::titled).findFirst());
    }

    /**
     * Gives the lines that stand between the bibliography anchor and its heading.
     *
     * @return the non-blank lines the anchor is detached from its heading by
     */
    List<SourceLine> detached() {
        return this.anchor()
            .map(anchor -> this.after(anchor.number()))
            .orElseGet(List::of)
            .stream()
            .takeWhile(line -> !titled(line))
            .toList();
    }

    /**
     * Gives the headings written after the bibliography, which the guideline leaves no room for.
     *
     * @return those headings, in the order they are written
     */
    List<SourceLine> trailing() {
        int opened = this.heading().map(SourceLine::number).orElse(Integer.MAX_VALUE);
        return this.written()
            .stream()
            .filter(line -> line.number() > opened)
            .filter(BibliographySection::titled)
            .toList();
    }

    /**
     * Gives the lines inside the bibliography that are neither an entry nor a field of one.
     *
     * @return those lines, in the order they are written
     */
    List<SourceLine> foreign() {
        int opened = this.heading().map(SourceLine::number).orElse(Integer.MAX_VALUE);
        return this.written()
            .stream()
            .filter(line -> line.number() > opened)
            .filter(line -> !ITEM.matcher(line.text().strip()).find())
            .filter(line -> !EntryBlock.continuing(line.text().strip()))
            .filter(line -> !titled(line))
            .toList();
    }

    /**
     * Gives every line the document writes an attribute or an anchor the guideline forbids on.
     *
     * @return the lines carrying the native bibliography attribute or a triple-bracket anchor
     */
    List<SourceLine> forbidden() {
        return this.written()
            .stream()
            .filter(line -> ATTRIBUTE.equals(line.text().strip()) || TRIPLE.matcher(line.text()).find())
            .toList();
    }

    /**
     * Reads the title a heading line is written with.
     *
     * @param line the line to read
     * @return the title, or nothing when the line is not a heading
     */
    static Optional<String> title(SourceLine line) {
        return HEADING.matcher(line.text().strip()).results().map(match -> match.group(2).strip()).findFirst();
    }

    private static boolean titled(SourceLine line) {
        return title(line).isPresent();
    }

    private List<SourceLine> after(int number) {
        return this.written()
            .stream()
            .filter(line -> line.number() > number)
            .filter(line -> !line.text().isBlank())
            .toList();
    }
}
