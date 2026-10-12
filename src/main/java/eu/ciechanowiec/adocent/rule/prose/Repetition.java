package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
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
        = "(?iuU)\\b(\\p{L}+)\\s+\\1\\b";

    /*
     * Only a repetition the author wrote unbroken is a repetition. Markup between the two words is
     * blanked to spaces that read as the space between two words, so a line saying that a character
     * is `#` is a comment would otherwise be read as saying "is" twice in a row.
     */
    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(TWICE),
        "'%s' repeats the same word twice in a row",
        ProseLine::unbroken
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Repetition");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
