package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a sentence opening with a conjunction that adds nothing.
 *
 * <p>An opening conjunction promises a relation to the sentence before it and then names none, so the
 * reader carries an expectation the paragraph never settles. Deleting it leaves the same claim one
 * word shorter.
 */
record SentenceOpener() implements BuiltInCheck {

    private static final String OPENER
        = "(?:(?<=[;-]\\s)so|\\bSo)(?=[\\s,])";

    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(OPENER),
        "Sentence opens with '%s', which announces nothing the sentence does not say"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("SentenceOpener");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
