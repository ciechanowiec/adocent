package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a time of day written on a twelve-hour clock.
 *
 * <p>The guideline writes a time of day on a twenty-four hour clock and names the timezone beside
 * it, so every meridiem marker the ported style recognised is a defect here.
 */
record Clock() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\\d{1,2}[AP]M\\b|\\d{1,2} ?[ap]m\\b|\\d{1,2} ?[aApP]\\.[mM]\\."),
        "'%s' writes a time of day outside the twenty-four hour form the guideline fixes"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Clock");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
