package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.util.List;

/**
 * One document as every prose rule reads it.
 *
 * <p>Every rule of the group reads the same view, so asking for it here rather than assembling it in
 * each rule is what keeps prose rules reading one document the same way. A rule about wording
 * reads the lines of body prose, while a rule about a sentence can read the parsed paragraphs.
 *
 * @param parsed the parsed document to read
 */
record ProseReading(ParsedDocument parsed) {

    private static final String GROUP = "Prose";

    /**
     * Names one rule of the prose group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every line the document writes body prose on.
     *
     * @return the lines, each masked down to its body prose
     */
    List<ProseLine> lines() {
        return new ProseText(this.parsed()).lines();
    }

    /**
     * Gives every paragraph of body prose the document writes.
     *
     * @return the paragraphs, in the order the document writes them
     */
    List<Paragraph> paragraphs() {
        return new ProseText(this.parsed()).paragraphs();
    }
}
