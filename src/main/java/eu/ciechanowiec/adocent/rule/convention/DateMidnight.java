package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a clock reading of twelve that names neither midnight nor noon.
 */
record DateMidnight() implements BuiltInCheck {

    private static final String MESSAGE = "'%s' reads as midnight to one reader and as noon to another";

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(MeridiemTime.START + "12(?::00){0,2}\\h*" + MeridiemTime.MARKER + MeridiemTime.END)
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateMidnight");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed, MESSAGE);
    }
}
