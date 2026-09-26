package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;

/**
 * Objects to the wrong collective noun for a group of animals.
 *
 * <p>The corpus is matched however the phrase is cased, because a collective noun opens a sentence
 * as readily as it stands inside one.
 */
record GroupTerms() implements BuiltInCheck {

    private static final SwappedWording SWEEP = SwappedWording.of(
        "terminology/group-terms",
        WordingCase.ANY,
        "'%s' is not the collective noun of the group, which is '%s'"
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("GroupTerms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
