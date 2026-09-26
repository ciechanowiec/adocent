package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a statistic rounded to fewer decimal places than the claim it supports needs.
 *
 * <p>The rule reports at warning severity, so a document that rounds a statistic this way is
 * reported on rather than rejected.
 */
record DecimalPlaces() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("(?i)\\bp = 0\\.0{2,4}\\b"),
        "'%s' is rounded to fewer decimal places than the claim it supports needs"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DecimalPlaces");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
