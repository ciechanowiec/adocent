package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.facts.DocumentStructure;
import eu.ciechanowiec.adocent.facts.NativeFacts;
import eu.ciechanowiec.adocent.facts.ReferenceContext;
import eu.ciechanowiec.adocent.facts.SourceRecord;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native ownership and inline source markup assembled from the same existing parse.
 *
 * <p>The bibliography records and the structural ownership are read once, and both the inline markup
 * and the native facts of the document are assembled from that one reading.
 *
 * @param source    the expanded original source
 * @param parsed    the existing native parse
 * @param records   native bibliography ownership
 * @param structure native structural ownership, with no reference target documents assessed yet
 */
record DocumentMarkup(
    DocumentSource source, ParsedMarkup parsed, List<SourceRecord> records, DocumentStructure structure
) {

    DocumentMarkup {
        records = List.copyOf(records);
    }

    /**
     * Reads the bibliography records and the structural ownership out of the parsed tree.
     *
     * @param source  the expanded original source
     * @param parsed  the existing native parse
     * @param context shared source and language data
     */
    DocumentMarkup(DocumentSource source, ParsedMarkup parsed, ProseContext context) {
        this(source, parsed, new SourceRecords(source, parsed.root()).all(), context);
    }

    private DocumentMarkup(
        DocumentSource source, ParsedMarkup parsed, List<SourceRecord> records, ProseContext context
    ) {
        this(source, parsed, records, structure(parsed.root(), context, records));
    }

    /**
     * Sweeps the inline markup of the sources, bounding references by the native paragraphs.
     *
     * @return the inline markup of the document
     */
    MarkupIndex index() {
        return new MarkupSweep(this.source(), this.records(), this.structure()).index();
    }

    /**
     * Gives the native facts of the parse, with the verbatim blocks the parsed tree yielded.
     *
     * @param blocks the verbatim blocks, each with its native origin when one was established
     * @return the native facts the built-in rules read beside the document
     */
    NativeFacts facts(List<ReadBlock> blocks) {
        return new NativeFacts(
            this.records(),
            new NativeHeadings(this.source(), this.parsed().root(), this.parsed().attributes()).all(),
            blocks.stream().flatMap(read -> read.assessed().stream()).toList(),
            this.structure()
        );
    }

    private static DocumentStructure structure(
        StructuralNode root, ProseContext context, Collection<SourceRecord> records
    ) {
        DocumentStructure read = new NativeStructure(
            root, context, records.stream().map(SourceRecord::position).collect(Collectors.toUnmodifiableSet())
        ).read();
        ReferenceContext references = read.references();
        return new DocumentStructure(
            read.bodies(), read.lists(), read.tables(), read.cells(),
            new ReferenceContext(
                references.paragraphs(), references.documents(), references.scopes(), references.visuals(),
                new NativeAbstracts(root).all()
            )
        );
    }
}
