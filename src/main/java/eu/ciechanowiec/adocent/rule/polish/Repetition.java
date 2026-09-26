package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a Polish word repeated immediately.
 *
 * <p>An immediate repetition is almost always a typing slip that survived a review, and a reader who
 * meets one stops to decide whether it was deliberate. Either way the second copy carries nothing.
 *
 * <p>The expression is written against the letters of the whole of Unicode rather than of ASCII,
 * because a Polish word that carries a diacritic would otherwise be read as two words with a
 * boundary in the middle of it.
 */
record Repetition() implements BuiltInCheck {

    private static final String TWICE = "(?U)\\b(\\p{L}+)\\s+\\1\\b";

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(TWICE), "'%s' repeats the same word twice in a row"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("Repetition");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
