package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RuleId;
import java.util.List;

/**
 * One document as every prose rule reads it.
 *
 * <p>Every rule of the group reads the same view, so asking for it here rather than assembling it in
 * each rule is what keeps thirty-eight rules reading one document the same way. A rule about wording
 * reads the lines of body prose. A rule about how a piece of prose opens reads the stretches
 * instead, because only the parse knows which column a stretch starts at.
 *
 * @param document the parsed document to read
 */
record ProseReading(Document document) {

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
        return new ProseText(this.document()).lines();
    }

    /**
     * Gives every stretch of body prose the document writes, read from where its wording starts.
     *
     * @return the stretches, in the order the document writes them
     */
    List<ProseUnit> units() {
        return new ProseText(this.document()).units();
    }

    /**
     * Gives every paragraph of body prose the document writes.
     *
     * @return the paragraphs, in the order the document writes them
     */
    List<Paragraph> paragraphs() {
        return new ProseText(this.document()).paragraphs();
    }
}
