package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentBody;
import eu.ciechanowiec.adocent.api.DocumentReading;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The building of the model out of one expansion and one parse.
 *
 * <p>Two readings of the document meet here. The parsed tree gives the structure and the body prose,
 * and the retained sources give the inline markup the parse resolves away. Both readings are of the
 * same expanded sources, so a cross reference the sources name and a section the tree names are
 * placed against the same lines and columns.
 *
 * @param expansion the expansion of the input and everything it includes
 * @param parsed    what one parse of the expanded sources produced
 * @param language  the language the document is read and checked in
 * @param input     the input file, relative to the root of the project repository
 */
record DocumentModel(SourceExpansion expansion, ParsedMarkup parsed, Language language, Path input) {

    /**
     * Builds the model.
     *
     * @return the document, with every collection in the order the document writes it
     */
    Document built() {
        DocumentSource source = this.expansion().source();
        ProseContext context = new ProseContext(
            new NodeSpan(source), new AttributeText(this.parsed().attributes()), this.language()
        );
        MarkupIndex index = new MarkupSweep(source).index();
        MarkupTree tree = new MarkupTree(context, this.parsed().root(), index.anchors());
        List<Paragraph> paragraphs = tree.paragraphs();
        return new Document(
            this.language(),
            this.input(),
            new DocumentReading(this.parsed().attributes(), this.expansion().includedFiles(), this.complaints()),
            new DocumentBody(
                tree.sections(), paragraphs, tree.listItems(), tree.blocks(), tree.cells(paragraphs)
            ),
            index,
            source,
            this.whole(source)
        );
    }

    private List<RenderDiagnostic> complaints() {
        Collection<RenderDiagnostic> gathered = new ArrayList<>(this.expansion().diagnostics());
        gathered.addAll(this.parsed().diagnostics());
        return List.copyOf(gathered);
    }

    /*
     * A document whose every line was an include directive that project path safety refused expands
     * to no line at all, and so does an empty file. Such a document still has to be placed somewhere,
     * and the only location left is the first column of the input itself.
     */
    private SourceSpan whole(DocumentSource source) {
        if (source.count() == 0) {
            return new SourceSpan(this.input(), 1, 1, 1, 1);
        }
        SourceLine last = source.at(source.count());
        return new SourceSpan(source.at(1).path(), 1, 1, last.number(), Math.max(1, last.text().length()));
    }
}
