package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.util.List;

/**
 * Rejects CRLF archive bytes whose assessed commit stores the same text with LF endings.
 *
 * @param evidence the shared assessment of the document and its archived sources
 */
record LineEndings(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("LineEndings");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().pinning(parsed).lineEndings();
    }
}
