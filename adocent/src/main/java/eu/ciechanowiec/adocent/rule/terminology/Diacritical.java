package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a borrowed word stripped of the diacritics it is written with.
 *
 * <p>The corpus is matched however the word is cased, because a borrowed word keeps its diacritics
 * at the start of a sentence as well as inside one.
 */
record Diacritical() implements BuiltInCheck {

    private static final String MESSAGE = "'%s' is written without the diacritics of '%s'";

    private static final SwappedWording SWEEP = SwappedWording.of(
        "terminology/diacritical",
        WordingCase.ANY
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Diacritical");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed, MESSAGE);
    }
}
