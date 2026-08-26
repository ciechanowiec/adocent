package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a word shortened in prose where the whole word belongs.
 *
 * <p>The corpus is the one the previous documentation project linted with, and it is matched however
 * the shortened word is cased, because a shortening is the same shortening wherever a sentence puts
 * it.
 */
record Abbreviations() implements BuiltInCheck {

    private static final SwappedWording SWEEP = SwappedWording.of(
        "terminology/abbreviations",
        WordingCase.ANY,
        "'%s' shortens a word that prose writes out as '%s'"
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Abbreviations");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
