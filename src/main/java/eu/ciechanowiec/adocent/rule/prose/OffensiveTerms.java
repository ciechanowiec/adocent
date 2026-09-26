package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a term that demeans a group.
 *
 * <p>A term of this kind tells part of the audience that the document was not written for them, and
 * no technical point ever needs it. Nothing is lost by removing it because it was carrying nothing
 * technical in the first place.
 */
record OffensiveTerms() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("offensive-terms"),
        "'%s' demeans a group and belongs in no document"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("OffensiveTerms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
