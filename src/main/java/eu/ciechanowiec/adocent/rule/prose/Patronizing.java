package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a label telling the reader a task is undemanding.
 *
 * <p>Telling a reader that a task is easy adds nothing when the task goes well and insults the reader
 * when it does not. The steps are the content, and a reader who has them can judge the effort
 * without being told what to feel about it.
 */
record Patronizing() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("patronizing"),
        "'%s' tells the reader the task is undemanding instead of stating the steps"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Patronizing");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
