package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a comma or a period written outside the quotation mark it belongs inside.
 *
 * <p>A question mark behind a closing quotation mark is left alone, while the token of the ported
 * {@code English.Quotes} objected to it as well. The specification names the comma and the period
 * and nothing else, and a question mark outside a quotation is a question about the quotation
 * rather than a defect.
 */
record QuotePunctuation() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\"[^\"]+\"[.,]"),
        "'%s' leaves the comma or the period outside the quotation mark"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("QuotePunctuation");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
