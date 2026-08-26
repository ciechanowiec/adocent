package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a phrase announcing structure and carrying no content.
 *
 * <p>A filler phrase tells the reader that a sentence is coming rather than telling them anything.
 * Deleting it leaves the sentence it introduced intact, which is the test that shows it was
 * carrying nothing.
 */
record FillerPhrases() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("filler-phrases"),
        "Filler phrase '%s' announces structure and carries no content"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("FillerPhrases");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
