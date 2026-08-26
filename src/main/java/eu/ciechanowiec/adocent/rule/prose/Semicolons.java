package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a semicolon joining two independent clauses.
 *
 * <p>A semicolon hides the boundary between two statements inside one line, so a reader scanning for
 * sentences passes over one of them. Two sentences carry the same content and each can be quoted
 * on its own.
 */
record Semicolons() implements BuiltInCheck {

    private static final String SEMICOLON
        = ";";

    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(SEMICOLON),
        "Semicolon joining two clauses that two sentences state more plainly"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Semicolons");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
