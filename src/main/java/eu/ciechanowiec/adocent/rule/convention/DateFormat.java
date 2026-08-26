package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a date written in anything but the year, month and day form of the standard.
 */
record DateFormat() implements BuiltInCheck {

    /*
     * Three forms are read as defects. Two of them are the forms the ported style English.DateFormat
     * objected to: a date written as three numbers separated by periods or slashes, and a date
     * written as a day, a month name and a year. The third is the month, day and year form that the
     * ported style recommended in their place, which the guideline no longer allows, because the
     * guideline fixes the form of a date as the one the international standard writes.
     */
    private static final String MONTHS = "Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May"
        + "|June?|July?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?";

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(
            "(?i)\\d{1,2}[./]\\d{1,2}[./]\\d{4}"
                + "|\\d{1,2} (?:" + MONTHS + ") \\d{4}"
                + "|(?:" + MONTHS + ") \\d{1,2}, \\d{4}"
        ),
        "'%s' writes a date outside the year, month and day form of the standard"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateFormat");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
