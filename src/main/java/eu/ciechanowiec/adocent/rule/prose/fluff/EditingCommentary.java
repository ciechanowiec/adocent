package eu.ciechanowiec.adocent.rule.prose.fluff;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.anchor.EditingDeclarations;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;

/**
 * Reports explicit commentary about editing this document according to its controlled guideline.
 *
 * <p>The finite declaration identifies an actual section of this input and the actual guideline.
 * Bare deictics and generic service language do not establish those relationships.
 */
public record EditingCommentary() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ProseReading.rule("EditingCommentary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new EditingDeclarations(parsed).findings();
    }
}
