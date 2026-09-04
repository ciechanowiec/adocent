package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects an unpinned archived source of a published document.
 *
 * <p>A committed file cannot change without leaving a trace, and that is what makes a citation of an
 * archived copy worth anything. A document that is itself committed and unchanged has been
 * published, so an archived source of it that version control does not pin cites bytes that may
 * already have moved, with nothing anywhere to say that they did.
 *
 * @param evidence what version control says about a document and its sources, asked once each
 */
record GitPinned(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("GitPinned");
    }

    @Override
    public List<Finding> findings(Document document) {
        return this.evidence().pinning(document).reported(GitMode.PINNED);
    }
}
