package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.DocumentStructure;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.api.ReferenceContext;
import eu.ciechanowiec.adocent.api.SourceRecord;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native ownership and inline source markup assembled from the same existing parse.
 *
 * @param source  the expanded original source
 * @param root    the existing native tree
 * @param context shared source and language data
 * @param records native bibliography ownership
 */
record DocumentMarkup(DocumentSource source, StructuralNode root, ProseContext context, List<SourceRecord> records) {

    DocumentMarkup {
        records = List.copyOf(records);
    }

    MarkupIndex built() {
        DocumentStructure structure = this.withAbstracts(
            new NativeStructure(
                this.root(), this.context(),
                this.records().stream().map(SourceRecord::position).collect(Collectors.toUnmodifiableSet())
            ).read()
        );
        MarkupIndex inline = new MarkupSweep(this.source(), this.records(), structure).index();
        return new MarkupIndex(
            inline.anchors(), inline.references(), inline.footnotes(), inline.bibliography(), Optional.of(structure)
        );
    }

    private DocumentStructure withAbstracts(DocumentStructure structure) {
        ReferenceContext references = structure.references();
        return new DocumentStructure(
            structure.bodies(), structure.lists(), structure.tables(), structure.cells(),
            new ReferenceContext(
                references.paragraphs(), references.documents(), references.scopes(), references.visuals(),
                new NativeAbstracts(this.root()).all()
            )
        );
    }
}
