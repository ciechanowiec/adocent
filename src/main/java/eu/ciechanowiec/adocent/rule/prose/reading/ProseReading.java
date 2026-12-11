package eu.ciechanowiec.adocent.rule.prose.reading;

import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
public record ProseReading(ParsedDocument parsed) {

    private static final String GROUP = "Prose";

    /**
     * Names one rule of the prose group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    public static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every line the document writes body prose on.
     *
     * @return the lines, each masked down to its body prose
     */
    public List<ProseLine> lines() {
        return new ProseText(this.parsed()).lines();
    }

    /**
     * Gives every line the document writes body prose on, with the author's own quotations kept.
     *
     * <p>A rule judging a word or a phrase wherever the author wrote it reads these lines, so a
     * phrase it objects to is objected to inside a quotation in the author's own words as well.
     *
     * @return the lines, each masked down to its body prose and the author's own quotations
     */
    public List<ProseLine> quotingLines() {
        return this.lines().stream().map(ProseLine::quotations).toList();
    }

    /**
     * Gives every line an ordinary footnote of the document is written on, each footnote read apart.
     *
     * @return the lines, each masked down to the wording of one footnote
     */
    public List<ProseLine> noteLines() {
        return new NoteProse(this.parsed()).lines();
    }

    /**
     * Gives every paragraph of body prose the document writes.
     *
     * @return the paragraphs, in the order the document writes them
     */
    public List<Paragraph> paragraphs() {
        return new ProseText(this.parsed()).paragraphs();
    }
}
