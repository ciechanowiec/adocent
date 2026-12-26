package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to the wrong demonym for a place.
 *
 * <p>The corpus is matched case for case, because a demonym is a proper noun and a lowercased one is
 * a different defect from the one this rule is about.
 */
record DenizenLabels() implements BuiltInCheck {

    private static final String MESSAGE = "'%s' is not the demonym of the place, which is '%s'";

    private static final SwappedWording SWEEP = SwappedWording.of(
        "terminology/denizen-labels",
        WordingCase.EXACT
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("DenizenLabels");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed, MESSAGE);
    }
}
