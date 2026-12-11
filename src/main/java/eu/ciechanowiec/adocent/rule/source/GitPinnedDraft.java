package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.git.GitMode;
import java.util.List;

/**
 * Warns about an unpinned archived source of a document still being written.
 *
 * <p>Pinning the archived sources is finished by the commit that records the document, so a
 * document that is not committed yet is told what is still unpinned rather than stopped for it.
 * Together with the rule about a committed document, this leaves no way for a committed document to
 * pass with source bytes version control does not pin.
 *
 * @param evidence what version control says about a document and its sources, asked once each
 */
record GitPinnedDraft(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("GitPinnedDraft");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().pinning(parsed).reported(GitMode.DRAFT);
    }
}
