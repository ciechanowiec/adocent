package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.expansion.SourceExpansion;
import eu.ciechanowiec.adocent.document.language.DocumentLanguage;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.Map;

/**
 * The reading of one input file into the document model.
 *
 * <p>This is the one way the model is built. The input is expanded first, so that every included
 * file passes project path safety before the parser is handed anything at all, and the parse then
 * runs over the expanded sources exactly once. Everything downstream reads the model that comes back,
 * so the document is never parsed a second time and never read two ways.
 *
 * <p>A conversion profile reads the document with its attributes set, so the conditionals of the
 * document decide what the model holds the way they decide what the profile's outputs hold. Every
 * other reading sets none.
 *
 * @param repository the project repository every path is confined to
 * @param input      the input file, already verified against the repository
 * @param fallback   the language a file whose name does not name one is read in
 * @param attributes the attributes the parse sets ahead of the document, each outranking a
 *                   declaration of the same attribute in it
 */
public record DocumentParse(
    ProjectRepository repository, SafePath input, Language fallback, Map<String, String> attributes
) {

    /**
     * Keeps an unchangeable copy of the attributes.
     */
    public DocumentParse {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Reads the input file with no attribute set ahead of the document.
     *
     * @param repository the project repository every path is confined to
     * @param input      the input file, already verified against the repository
     * @param fallback   the language a file whose name does not name one is read in
     */
    public DocumentParse(ProjectRepository repository, SafePath input, Language fallback) {
        this(repository, input, fallback, Map.of());
    }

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
            new MarkupParse(expansion.written().source(), relative, this.attributes()).performed(),
            new DocumentLanguage(written, this.fallback()).chosen(),
            relative
        ).built();
        return new ReferenceDocuments(this.repository(), document).attached();
    }
}
