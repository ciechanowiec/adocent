package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects an editing marker left in the text.
 *
 * <p>A marker of this kind is a note the author left for the author, and a reader who finds one
 * learns that the document is unfinished without learning what is missing. Either the work is done
 * or the gap is described in the prose.
 */
record Annotations() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.cased("annotations"),
        "Editing marker '%s' left in the text"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Annotations");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
