package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a range of numbers introduced by a word the dash between them already carries.
 *
 * <p>A date has two internal hyphens, neither of which replaces a word introducing an interval.
 * The date-shaped token is excluded before matching a range so that its year and month cannot be
 * mistaken for the endpoints. A timestamp keeps the same date prefix.
 *
 * <p>A Polish range is introduced by {@code między} or {@code pomiędzy}. The word {@code od} is left
 * alone, because {@code od 2-3 lat} also says since when something has lasted, which the dash
 * doesn't carry.
 */
record Ranges() implements BuiltInCheck {

    /*
     * The words are matched case for case. Neither the specification nor the guideline names a case
     * for them, so the rule reads the lowercase forms a range is ordinarily introduced with and
     * leaves a capitalized one alone.
     */
    private static final String RANGE = "\\s(?!\\d{4}-\\d{2}-\\d{2}(?!\\d))\\d+\\s?-\\s?\\d+";

    private static final BannedWording ENGLISH = new BannedWording(
        Pattern.compile("(?:from|between)" + RANGE)
    );

    private static final BannedWording POLISH = new BannedWording(
        Pattern.compile("(?<![\\p{L}\\p{N}_])(?:między|pomiędzy)" + RANGE)
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Ranges");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return (parsed.document().language() == Language.POLISH ? POLISH : ENGLISH).found(
            parsed, WordingCatalog.carried().text(ConventionMessage.RANGE_WORD, parsed.document().language())
        );
    }
}
