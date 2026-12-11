package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Objects to a word beside an acronym that repeats a word already expressed by that acronym.
 *
 * <p>Acronym case is retained while the surrounding words use scoped case folding. Unicode word
 * boundaries prevent a Polish letter from exposing the middle of a longer word as a new token.
 */
record RasSyndrome() implements BuiltInCheck {

    private static final Bilingual<BannedWording> SWEEP = Bilingual.of(
        language -> BannedWording.of(
            "terminology/ras-syndrome-%s".formatted(language.label()),
            WordingCase.EXACT_SCRIPT
        )
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("RASSyndrome");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed)
            .found(
                parsed, WordingCatalog.carried().text(
                    TerminologyMessage.ACRONYM_REPETITION, parsed.document().language()
                )
            );
    }
}
