package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to an acronym written with a period between its letters.
 *
 * <p>The letters are matched as uppercase letters of any alphabet rather than the twenty-six of the
 * English one. The rule applies to a document in either language, so it has to recognize an acronym
 * written in either alphabet.
 */
record AcronymPeriods() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\\b(?:\\p{Lu}\\.){3,}"),
        "'%s' writes a period between the letters of an acronym"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("AcronymPeriods");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
