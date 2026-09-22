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
import eu.ciechanowiec.adocent.api.SourceRecord;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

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
        DocumentReading reading = this.reading(source);
        MarkupIndex index = this.markup(source, context, reading);
        MarkupTree tree = new MarkupTree(context, this.parsed().root(), index.anchors());
        List<Paragraph> paragraphs = tree.paragraphs();
        return new Document(
            this.language(),
            this.input(),
            reading,
            new DocumentBody(
                tree.sections(), paragraphs, tree.listItems(), tree.blocks(), tree.cells(paragraphs)
            ),
            index,
            source,
            this.whole(source)
        );
    }

    private DocumentReading reading(DocumentSource source) {
        return new DocumentReading(
            this.parsed().attributes(), this.expansion().includedFiles(), this.complaints(),
            Optional.of(new SourceRecords(source, this.parsed().root()).all()),
            Optional.of(new NativeHeadings(source, this.parsed().root(), this.parsed().attributes()).all())
        );
    }

    private MarkupIndex markup(DocumentSource source, ProseContext context, DocumentReading reading) {
        List<SourceRecord> records = reading.sourceRecords().orElseThrow();
        MarkupIndex inline = new MarkupSweep(source, records).index();
        return new MarkupIndex(
            inline.anchors(), inline.references(), inline.footnotes(), inline.bibliography(),
            Optional.of(
                new NativeStructure(
                    this.parsed().root(), context,
                    records.stream().map(SourceRecord::position).collect(Collectors.toUnmodifiableSet())
                ).read()
            )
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
