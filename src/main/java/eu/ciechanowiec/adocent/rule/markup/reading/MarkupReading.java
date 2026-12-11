package eu.ciechanowiec.adocent.rule.markup.reading;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One document as every markup rule reads it.
 *
 * <p>Notation checks read the original lines and use the shared author exclusions to distinguish
 * live markup from displayed examples. The checks of source characters use a separate authored view
 * so that ordinary notes and source descriptions can be checked without changing notation scope.
 *
 * @param parsed the parsed document to read
 */
public record MarkupReading(ParsedDocument parsed) {

    private static final String GROUP = "Markup";

    /**
     * Names one rule of the markup group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    public static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every line of the document, in the order the document writes them.
     *
     * @return the lines, each read as a markup rule reads it
     */
    public List<MarkupLine> lines() {
        return new MarkupSource(this.document().source()).lines();
    }

    /**
     * Gives the lines the document writes as markup of its own.
     *
     * @return the lines standing outside every verbatim block and comment
     */
    public List<MarkupLine> prose() {
        return this.lines().stream().filter(MarkupLine::prose).toList();
    }

    /**
     * Gives the one-based numbers of the lines that carry no author-written wording at all.
     *
     * @return the numbers of the comment, attribute, block-attribute, verbatim and bibliography lines
     */
    public Set<Integer> excluded() {
        return new AuthorWording(this.parsed()).excluded();
    }

    /**
     * Gives the identifiers of the anchors the bibliography declares.
     *
     * <p>AsciiDoc gives a bibliography anchor its own bracketed identifier as reference text, so an
     * angle-bracket citation to a source renders correctly. Every reference rule therefore has to know
     * which identifiers name a source.
     *
     * @return those identifiers
     */
    public Set<String> bibliography() {
        return this.document()
            .markup()
            .bibliography()
            .stream()
            .map(BibliographyEntry::anchor)
            .map(Anchor::id)
            .collect(Collectors.toUnmodifiableSet());
    }

    private Document document() {
        return this.parsed().document();
    }
}
