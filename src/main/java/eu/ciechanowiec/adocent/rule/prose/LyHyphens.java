package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a hyphen after an adverb ending in ly.
 *
 * <p>An adverb ending in ly can modify only the word after it, so the hyphen resolves an ambiguity
 * that never arises. Dropping it removes a character and changes nothing a reader understands.
 */
record LyHyphens() implements BuiltInCheck {

    private static final String HYPHENATED
        = "\\b[^\\s-]+ly-\\w+\\b";

    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(HYPHENATED),
        "'%s' hyphenates after an adverb ending in 'ly', which reads as one word already"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("LyHyphens");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
