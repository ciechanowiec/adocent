package eu.ciechanowiec.adocent.rule.drawio;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * One catalogued structural predicate over the shared assessment of each image's embedded source.
 *
 * @param name     the explicitly registered predicate
 * @param evidence shared bounded asset assessments
 */
public record DrawioCheck(String name, DrawioEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return RuleId.of("Diagram", this.name());
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().findings(parsed, this.name());
    }
}
