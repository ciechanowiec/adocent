package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a word spelled the British way where the document spells it the American way.
 *
 * <p>The corpus is the one the previous documentation project linted with, and it is matched however
 * the word is cased, because a spelling is the same spelling wherever a sentence puts it. Its first
 * entry is an inflection rather than a word, which is what lets four entries cover every verb the
 * two spellings divide on.
 */
record AmericanSpelling() implements BuiltInCheck {

    private static final BannedWording SWEEP = BannedWording.of(
        "english/american-spelling",
        WordingCase.ANY,
        "'%s' is British spelling, where the document spells the word the American way"
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("AmericanSpelling");
    }

    @Override
    public List<Finding> findings(Document document) {
        return SWEEP.found(document);
    }
}
