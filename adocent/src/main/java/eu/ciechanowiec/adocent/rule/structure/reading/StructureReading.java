package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.document.line.TwoLineTitles;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiFunction;

/**
 * One document as every structure rule reads it.
 *
 * <p>A structure rule needs the same three readings of a document: the lines as their author wrote
 * them, the same lines with everything that is not author-written wording blanked out, and the
 * headings the two readings agree on. Asking for them here rather than assembling them in each rule
 * is what keeps every structure rule reading one document the same way.
 *
 * @param parsed the parsed document to read
 */
public record StructureReading(ParsedDocument parsed) {

    private static final String GROUP = "Structure";

    /**
     * Names one rule of the structure group.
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
     * @return the lines, each read as a structure rule reads it
     */
    public List<StructureLine> lines() {
        return new StructureSource(this.parsed()).lines();
    }

    /**
     * Gives everything a rule about markup walks: the document, and every table cell of it.
     *
     * <p>A rule that reads the markup of a line finds none inside a table, because one line of a
     * table carries the markup of every cell of a row at once. A cell that carries markup of its own
     * is therefore handed back as a document of its own, after the document it stands in, so that a
     * rule walks a cell the way it walks the document around it and counts neither against the
     * other.
     *
     * @return the lines of the document, followed by the lines of each such cell in the order the
     *         cells are written
     */
    public List<List<StructureLine>> readings() {
        List<StructureLine> written = this.lines();
        Collection<List<StructureLine>> found = new ArrayList<>();
        found.add(written);
        found.addAll(new CellLines(this.parsed(), written).all());
        return List.copyOf(found);
    }

    /**
     * Runs a list check against each source context and the parser's interpretation of its markers.
     *
     * @param check the check that distinguishes its own defects within one context
     * @return findings from the document body and its independently read table cells
     */
    public List<Finding> parsedLists(BiFunction<List<StructureLine>, SwallowedMarkup, List<Finding>> check) {
        List<List<StructureLine>> contexts = this.readings();
        SwallowedMarkup swallowed = SwallowedMarkup.of(this.document(), contexts.getFirst());
        return contexts.stream().flatMap(lines -> check.apply(lines, swallowed).stream()).toList();
    }

    /**
     * Gives the lines of the document with everything that is not author-written wording blanked out.
     *
     * @return the masked lines, line for line and column for column the lines they mask
     */
    public DocumentSource masked() {
        return new AuthorWording(this.parsed()).masked();
    }

    /**
     * Gives every heading of the document, in the order the document writes them.
     *
     * @return the headings, the document title among them
     */
    public List<Heading> headings() {
        return new Headings(
            this.lines(), this.masked(), new TwoLineTitles(this.parsed().document().source()).levels()
        ).all();
    }

    /**
     * Gives headings owned by the native document, preserving malformed-markup checks separately.
     *
     * @return actual heading occurrences
     */
    public List<Heading> actualHeadings() {
        return this.headings().stream().filter(
            heading -> this.parsed().facts().headings().stream().anyMatch(
                item -> item.position() == heading.index() + 1
            )
        ).toList();
    }

    /**
     * Gives the body of every heading of the document.
     *
     * @return the bodies, in the order the document writes their headings
     */
    public List<SectionBody> bodies() {
        return new SectionBodies(this.headings(), this.lines()).all();
    }

    /**
     * Gives every heading that opens a section rather than the document.
     *
     * @return the headings written with two equals signs or more
     */
    public List<Heading> sections() {
        return this.headings().stream().filter(heading -> heading.level() >= 2).toList();
    }

    private Document document() {
        return this.parsed().document();
    }
}
