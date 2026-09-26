package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a meridiem marker followed by the part of the day the marker already names.
 */
record DateRedundancy() implements BuiltInCheck {

    private static final String MORNING = "\\d{1,2} ?a\\.?m\\.? in the morning";

    private static final String EVENING = "\\d{1,2} ?p\\.?m\\.? in the evening";

    private static final String NIGHT = "\\d{1,2} ?p\\.?m\\.? at night";

    private static final String AFTERNOON = "\\d{1,2} ?p\\.?m\\.? in the afternoon";

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(
            "(?i)%s|%s|%s|%s".formatted(MORNING, EVENING, NIGHT, AFTERNOON)
        ),
        "'%s' names the part of the day the meridiem marker already carries"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateRedundancy");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
