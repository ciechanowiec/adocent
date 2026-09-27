package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a word shortened in prose where the whole word belongs.
 *
 * <p>The corpus is matched however the shortened word is cased, because a shortening is the same
 * shortening wherever a sentence puts it.
 */
record Abbreviations() implements BuiltInCheck {

    private static final Bilingual<SwappedWording> SWEEP = Bilingual.of(
        language -> SwappedWording.of(
            "terminology/abbreviations-%s".formatted(language.label()),
            WordingCase.ANY_SCRIPT,
            "'%s' shortens a word that prose writes out as '%s'"
        )
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Abbreviations");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}
