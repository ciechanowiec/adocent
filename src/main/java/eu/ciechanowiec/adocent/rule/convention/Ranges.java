package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a range of numbers introduced by a word the dash between them already carries.
 *
 * <p>A date has two internal hyphens, neither of which replaces a word introducing an interval.
 * The date-shaped token is excluded before matching a range so that its year and month cannot be
 * mistaken for the endpoints. A timestamp keeps the same date prefix.
 */
record Ranges() implements BuiltInCheck {

    /*
     * The two words are matched case for case. Neither the specification nor the guideline names a
     * case for them, so the rule reads the lowercase forms a range is ordinarily introduced with and
     * leaves a capitalized one alone.
     */
    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("(?:from|between)\\s(?!\\d{4}-\\d{2}-\\d{2}(?!\\d))\\d+\\s?-\\s?\\d+"),
        "'%s' introduces a range with a word the dash already carries"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Ranges");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
