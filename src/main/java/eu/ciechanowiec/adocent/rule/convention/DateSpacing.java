package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionDateMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a meridiem marker written hard against the number in front of it.
 */
record DateSpacing() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(MeridiemTime.START + MeridiemTime.HOUR + MeridiemTime.MARKER + MeridiemTime.END)
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateSpacing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(
            parsed, WordingCatalog.carried().text(ConventionDateMessage.MERIDIEM_SPACING, parsed.document().language())
        );
    }
}
