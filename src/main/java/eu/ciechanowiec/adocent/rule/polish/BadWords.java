package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a Polish filler phrase that carries no content.
 *
 * <p>Every entry of the corpus is a phrase a sentence reads the same way without. A reader who meets
 * one has to read it before finding out that it said nothing, so the sentence costs more and says no
 * more than the sentence with the phrase struck out.
 */
record BadWords() implements BuiltInCheck {

    private static final BannedWording SWEEP = BannedWording.of(
        "polish/bad-words",
        WordingCase.ANY_SCRIPT,
        "'%s' is a filler phrase, and the sentence says the same with it struck out"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("BadWords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
