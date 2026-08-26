package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a first-person plural pronoun.
 *
 * <p>A first-person plural leaves the reader to decide who is included in it, and the two readings,
 * the authors alone and the authors with the reader, carry different obligations. Naming the party
 * removes the choice.
 *
 * <p>The summary of the rule speaks of an introduction, and the specification defines no such section
 * and no way for a document to mark one. The rule therefore reads every stretch of body prose
 * alike, which is the only reading the specification fixes.
 */
record FirstPersonPlural() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("first-person-plural"),
        "First-person plural '%s' names a group the reader cannot identify"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("FirstPersonPlural");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
