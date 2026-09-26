package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;

/**
 * The reading of one input file into the document model.
 *
 * <p>This is the one way the model is built. The input is expanded first, so that every included
 * file passes project path safety before the parser is handed anything at all, and the parse then
 * runs over the expanded sources exactly once. Everything downstream reads the model that comes back,
 * so the document is never parsed a second time and never read two ways.
 *
 * @param repository the project repository every path is confined to
 * @param input      the input file, already verified against the repository
 * @param fallback   the language a file whose name does not name one is read in
 */
public record DocumentParse(ProjectRepository repository, SafePath input, Language fallback) {

    /**
     * Reads the input file, and everything it includes, into the model.
     *
     * @return the document model
     */
    public Document model() {
        return this.parsed().document();
    }

    /**
     * Reads the input file, and everything it includes, into the model and the native facts beside it.
     *
     * @return the document model together with the native facts of the same parse
     */
    public ParsedDocument parsed() {
        SourceExpansion expansion = new SourceExpansion(this.repository(), this.input());
        Path written = this.input().value();
        Path relative = this.repository().root().relativize(written);
        ParsedDocument document = new DocumentModel(
            expansion,
            new MarkupParse(expansion.source(), relative).performed(),
            new DocumentLanguage(written, this.fallback()).chosen(),
            relative
        ).built();
        return new ReferenceDocuments(this.repository(), document).attached();
    }
}
