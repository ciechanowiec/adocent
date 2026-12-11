package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionDateMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a meridiem marker followed by the part of the day the marker already names.
 */
record DateRedundancy() implements BuiltInCheck {

    private static final Bilingual<BannedWording> SWEEP = new Bilingual<>(
        sweep("in the morning", "in the (?:evening|afternoon)|at night"),
        sweep("rano|przed południem", "po południu|wieczorem|w nocy")
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateRedundancy");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(
            parsed, WordingCatalog.carried().text(ConventionDateMessage.PART_OF_DAY, parsed.document().language())
        );
    }

    private static BannedWording sweep(String morning, String evening) {
        return new BannedWording(
            Pattern.compile(
                "(?iu)" + MeridiemTime.START + MeridiemTime.HOUR
                    + "\\h*(?:(?:am|a\\.m\\.)\\h+(?:" + morning + ")|(?:pm|p\\.m\\.)\\h+(?:"
                    + evening + "))" + MeridiemTime.END
            )
        );
    }
}
