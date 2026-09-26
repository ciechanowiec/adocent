package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to an amount that writes both the currency symbol and the name of the currency.
 */
record Currency() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("(?i)\\$\\d* ?(?:dollars|usd|us dollars)"),
        "'%s' writes the currency symbol and the name of the currency in one amount"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Currency");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
