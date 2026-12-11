package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * One catalogued structural predicate over the shared assessment of each image's embedded source.
 *
 * @param id       the explicitly registered predicate, named inside the group that registers it
 * @param evidence shared bounded asset assessments
 */
public record DrawioCheck(RuleId id, DrawioEvidence evidence) implements BuiltInCheck {

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().findings(parsed, this.id().name());
    }
}
