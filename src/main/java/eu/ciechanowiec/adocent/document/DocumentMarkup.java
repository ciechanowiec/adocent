package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.document.tree.NativeAbstracts;
import eu.ciechanowiec.adocent.document.tree.NativeHeadings;
import eu.ciechanowiec.adocent.document.tree.NativeStructure;
import eu.ciechanowiec.adocent.document.tree.ReadBlock;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.MarkupIndex;
import eu.ciechanowiec.adocent.facts.parse.DocumentStructure;
import eu.ciechanowiec.adocent.facts.parse.NativeFacts;
import eu.ciechanowiec.adocent.facts.parse.ReferenceContext;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native ownership and inline source markup assembled from the same existing parse.
 *
 * <p>The structural ownership is read once, and both the inline markup and the native facts of the
 * document are assembled from that one reading and the bibliography records read before it.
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
     * Reads the structural ownership out of the parsed tree.
     *
     * @param parsed  the existing native parse
     * @param reading the bibliography and the author wording read out of the same parse
     */
    DocumentMarkup(ParsedMarkup parsed, SourceReading reading) {
        this(
            reading.context().spans().source(), parsed, reading.records(),
            structure(parsed.root(), reading.context(), reading.records())
        );
    }

    /**
     * Sweeps the inline markup of the sources, bounding references by the native paragraphs.
     *
     * @param reading the bibliography and the author wording read out of the same parse
     * @return the inline markup of the document
     */
    MarkupIndex index(SourceReading reading) {
        return new MarkupSweep(this.structure(), reading.bibliography(), reading.context()).index();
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
            ), read.anchors(), read.descriptionTerms()
        );
    }
}
