package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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
 * @param repository the project the archived sources are kept in
 */
record GitPinnedDraft(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("GitPinnedDraft");
    }

    @Override
    public List<Finding> findings(Document document) {
        GitState git = new GitState(this.repository());
        return git.of(document.input()) == GitMode.DRAFT
            ? new PinnedSources(new SourceReading(document, this.repository()), git).findings()
            : List.of();
    }
}
