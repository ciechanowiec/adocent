package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to a descriptive phrase where English has a single adjective.
 *
 * <p>The corpus is matched case for case, and every entry of it is a lowercase phrase, so the rule
 * reads a phrase written the way prose writes it and leaves a capitalized one alone.
 */
record AnimalLabels() implements BuiltInCheck {

    private static final SwappedWording SWEEP = SwappedWording.of(
        "terminology/animal-labels",
        WordingCase.EXACT,
        "'%s' describes what the single adjective '%s' names"
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("AnimalLabels");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
