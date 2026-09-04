package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Warns about an unpinned archived source of a document still being written.
 *
 * <p>Pinning the archived sources is finished by the commit that publishes the document, so a
 * document that is not committed yet is told what is still unpinned rather than stopped for it.
 * Together with the rule about a published document, this leaves no way for a committed document to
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
    public List<Finding> findings(Document document) {
        return this.evidence().pinning(document).reported(GitMode.DRAFT);
    }
}
