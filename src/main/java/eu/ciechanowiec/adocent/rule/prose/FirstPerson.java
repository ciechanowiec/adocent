package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a first-person singular pronoun.
 *
 * <p>Technical documentation describes a system, not the person who wrote about it, and a reader who
 * meets the author in a sentence has to work out whose experience is being reported. Naming the
 * system instead makes the sentence checkable.
 */
record FirstPerson() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.shaped("(?:%s)", "first-person"),
        "First-person singular '%s' puts the author in front of the subject"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("FirstPerson");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
