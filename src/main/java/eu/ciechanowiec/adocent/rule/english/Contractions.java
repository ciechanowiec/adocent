package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to an expanded form where the contraction is what a reader would speak.
 *
 * <p>The corpus is the one the previous documentation project linted with, and it is matched however
 * the phrase is cased, because a phrase that opens a sentence is the same phrase that stands inside
 * one.
 */
record Contractions() implements BuiltInCheck {

    private static final SwappedWording SWEEP = SwappedWording.of(
        "english/contractions",
        WordingCase.ANY,
        "'%s' writes out in full what a reader speaks as '%s'"
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("Contractions");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
