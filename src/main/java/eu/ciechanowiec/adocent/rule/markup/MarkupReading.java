package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One document as every markup rule reads it.
 *
 * <p>A markup rule needs one of two readings of a document, and which of the two it needs follows
 * from what it judges. A rule about notation reads the lines as their author wrote them, because the
 * notation is exactly what the author-written wording view blanks out. A rule about the characters
 * of the wording reads that view instead. Asking for both here rather than assembling them in each
 * rule is what keeps twenty-eight rules reading one document the same way.
 *
 * @param document the parsed document to read
 */
record MarkupReading(Document document) {

    private static final String GROUP = "Markup";

    /**
     * Names one rule of the markup group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every line of the document, in the order the document writes them.
     *
     * @return the lines, each read as a markup rule reads it
     */
    List<MarkupLine> lines() {
        return new MarkupSource(this.document().source()).lines();
    }

    /**
     * Gives the lines the document writes as markup of its own.
     *
     * @return the lines standing outside every verbatim block and comment
     */
    List<MarkupLine> prose() {
        return this.lines().stream().filter(MarkupLine::prose).toList();
    }

    /**
     * Gives the lines of the document with everything that is not author-written wording blanked out.
     *
     * @return the masked lines, line for line and column for column the lines they mask
     */
    DocumentSource wording() {
        return new AuthorWording(this.document().source()).masked();
    }

    /**
     * Gives the one-based numbers of the lines that carry no author-written wording at all.
     *
     * @return the numbers of the comment, attribute, block-attribute, verbatim and bibliography lines
     */
    Set<Integer> excluded() {
        return new AuthorWording(this.document().source()).excluded();
    }

    /**
     * Gives the identifiers of the anchors the bibliography declares.
     *
     * <p>AsciiDoc gives a bibliography anchor its own bracketed identifier as reference text, so a
     * reference to a source renders correctly in forms that would render nothing anywhere else. Every
     * reference rule therefore has to know which identifiers name a source.
     *
     * @return those identifiers
     */
    Set<String> bibliography() {
        return this.document()
            .markup()
            .bibliography()
            .stream()
            .map(BibliographyEntry::anchor)
            .map(Anchor::id)
            .collect(Collectors.toUnmodifiableSet());
    }
}
