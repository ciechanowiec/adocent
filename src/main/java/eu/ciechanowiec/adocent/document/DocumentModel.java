package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.expansion.SourceExpansion;
import eu.ciechanowiec.adocent.document.tree.MarkupTree;
import eu.ciechanowiec.adocent.document.tree.ReadBlock;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentBody;
import eu.ciechanowiec.adocent.facts.DocumentReading;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkupIndex;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The building of the model out of one expansion and one parse.
 *
 * <p>The bibliography and the author wording are read first, as the {@link SourceReading}, because
 * every sentence of the model carries its author wording.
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
     * Builds the model and the native facts of the same parse.
     *
     * @return the document, with every collection in the order the document writes it, and its facts
     */
    ParsedDocument built() {
        DocumentSource source = this.expansion().written().source();
        SourceReading reading = SourceReading.of(source, this.parsed(), this.language());
        DocumentMarkup markup = new DocumentMarkup(this.parsed(), reading);
        MarkupIndex index = markup.index(reading);
        MarkupTree tree = new MarkupTree(reading.context(), this.parsed().root(), index.anchors());
        List<ReadBlock> blocks = tree.blocks();
        return new ParsedDocument(this.document(source, index, tree, blocks), markup.facts(blocks));
    }

    private Document document(DocumentSource source, MarkupIndex index, MarkupTree tree, List<ReadBlock> blocks) {
        List<Paragraph> paragraphs = tree.paragraphs();
        return new Document(
            this.language(),
            this.input(),
            new DocumentReading(
                this.parsed().attributes(), this.expansion().includedFiles(), this.complaints(),
                this.expansion().written().directives()
            ),
            new DocumentBody(
                tree.sections(), paragraphs, tree.listItems(), blocks.stream().map(ReadBlock::block).toList(),
                tree.cells(paragraphs)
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
     *
     * A span names one file, and the expanded sources run through as many files as the document
     * includes. The whole of the document is therefore stated against the input, from the first line
     * the input contributed to the last one, which is the reading an author expects of a location
     * given for the document they named. An input contributing no line of its own - a file holding
     * nothing but one include directive - is stated against the file the document does begin in,
     * because a span over a file that lent the document nothing would name lines the document never
     * read.
     */
    private SourceSpan whole(DocumentSource source) {
        if (source.count() == 0) {
            return new SourceSpan(this.input(), 1, 1, 1, 1);
        }
        List<SourceLine> own = writtenIn(source, this.input());
        List<SourceLine> named = own.isEmpty() ? writtenIn(source, source.at(1).path()) : own;
        SourceLine first = named.getFirst();
        SourceLine last = named.getLast();
        return new SourceSpan(first.path(), first.number(), 1, last.number(), Math.max(1, last.text().length()));
    }

    private static List<SourceLine> writtenIn(DocumentSource source, Path path) {
        Collection<SourceLine> written = new ArrayList<>();
        for (int number = 1; number <= source.count(); number += 1) {
            SourceLine line = source.at(number);
            if (line.path().equals(path)) {
                written.add(line);
            }
        }
        return List.copyOf(written);
    }
}
