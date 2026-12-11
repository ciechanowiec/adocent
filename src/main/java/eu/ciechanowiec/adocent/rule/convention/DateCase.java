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
 * Objects to a lowercase meridiem marker written without the periods that form takes.
 *
 * <p>The marker is matched case for case, because the case of the marker is what the rule is about:
 * an uppercase one is judged by the rule about the clock instead.
 */
record DateCase() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(MeridiemTime.START + MeridiemTime.HOUR + "\\h*[ap]m" + MeridiemTime.END)
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(
            parsed, WordingCatalog.carried().text(ConventionDateMessage.MERIDIEM_CASE, parsed.document().language())
        );
    }
}
