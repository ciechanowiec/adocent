package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.git.GitMode;
import java.util.List;

/**
 * Rejects an unpinned archived source of a document matching the assessed commit.
 *
 * <p>The root and included sources must establish the committed-document trigger together.
 * Archive presence, raw bytes and staged state are checked against that same fixed commit.
 *
 * @param evidence what version control says about a document and its sources, asked once each
 */
record GitPinned(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("GitPinned");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().pinning(parsed).reported(GitMode.PINNED);
    }
}
