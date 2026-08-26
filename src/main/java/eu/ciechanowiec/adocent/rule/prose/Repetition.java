package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a word repeated immediately.
 *
 * <p>An immediate repetition is almost always a typing slip that survived a review, and a reader who
 * meets one stops to decide whether it was deliberate. Either way the second copy carries nothing.
 */
record Repetition() implements BuiltInCheck {

    private static final String TWICE
        = "\\b(\\p{Alpha}+)\\s+\\1\\b";

    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(TWICE),
        "'%s' repeats the same word twice in a row"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Repetition");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
