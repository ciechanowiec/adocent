package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a word that repeats the word the acronym in front of it already ends with.
 *
 * <p>The corpus is matched case for case, because every entry of it opens with an acronym and an
 * acronym written in lowercase is not the acronym.
 */
record RasSyndrome() implements BuiltInCheck {

    private static final BannedWording SWEEP = BannedWording.of(
        "terminology/ras-syndrome",
        WordingCase.EXACT,
        "'%s' repeats the word the acronym in front of it already ends with"
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("RASSyndrome");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
