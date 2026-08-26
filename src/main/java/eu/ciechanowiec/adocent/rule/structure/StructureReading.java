package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.List;

/**
 * One document as every structure rule reads it.
 *
 * <p>A structure rule needs the same three readings of a document: the lines as their author wrote
 * them, the same lines with everything that is not author-written wording blanked out, and the
 * headings the two readings agree on. Asking for them here rather than assembling them in each rule
 * is what keeps seventeen rules reading one document the same way.
 *
 * @param document the parsed document to read
 */
record StructureReading(Document document) {

    private static final String GROUP = "Structure";

    /**
     * Names one rule of the structure group.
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
     * @return the lines, each read as a structure rule reads it
     */
    List<StructureLine> lines() {
        return new StructureSource(this.document()).lines();
    }

    /**
     * Gives the lines of the document with everything that is not author-written wording blanked out.
     *
     * @return the masked lines, line for line and column for column the lines they mask
     */
    DocumentSource masked() {
        return new AuthorWording(this.document().source()).masked();
    }

    /**
     * Gives every heading of the document, in the order the document writes them.
     *
     * @return the headings, the document title among them
     */
    List<Heading> headings() {
        return new Headings(this.lines(), this.masked()).all();
    }

    /**
     * Gives the body of every heading of the document.
     *
     * @return the bodies, in the order the document writes their headings
     */
    List<SectionBody> bodies() {
        return new SectionBodies(this.headings(), this.lines()).all();
    }

    /**
     * Gives every heading that opens a section rather than the document.
     *
     * @return the headings written with two equals signs or more
     */
    List<Heading> sections() {
        return this.headings().stream().filter(heading -> heading.level() >= 2).toList();
    }
}
