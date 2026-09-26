package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a unit written hard against the number it measures.
 *
 * <p>The units are matched case for case, because the case of a unit symbol is part of the symbol:
 * a megabyte and a millibit are told apart by nothing else.
 */
record Units() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\\b\\d+(?:B|kB|MB|GB|TB)|\\b\\d+(?:ns|ms|s|min|h|d)"),
        "'%s' writes no non-breaking space between the number and the unit"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Units");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
