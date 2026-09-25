package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentStructure;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.api.ReferenceContext;
import eu.ciechanowiec.adocent.api.ReferenceDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * One-level assessment of safe local AsciiDoc destinations, with no recursive reference traversal.
 *
 * @param repository the containing repository
 * @param document   the already parsed input
 */
record ReferenceDocuments(ProjectRepository repository, Document document) {

    /**
     * Adds target facts while keeping the current document's original parse and source contexts.
     *
     * @return the same input model with its independently supplied targets assessed
     */
    Document attached() {
        DocumentStructure structure = this.document().markup().structure().orElseThrow();
        List<ReferenceDocument> targets = this.document().markup().references().stream()
            .map(reference -> reference.target().split("#", -1)[0])
            .filter(path -> path.endsWith(".adoc"))
            .flatMap(path -> this.path(path).stream()).distinct()
            .filter(path -> !path.equals(this.document().input()))
            .flatMap(path -> this.repository().verified(this.repository().root().resolve(path)).stream())
            .filter(path -> Files.isRegularFile(path.value())).map(this::assessed).toList();
        MarkupIndex markup = this.document().markup();
        return new Document(
            this.document().language(), this.document().input(), this.document().reading(), this.document().body(),
            new MarkupIndex(
                markup.anchors(), markup.references(), markup.footnotes(), markup.bibliography(),
                Optional.of(
                    new DocumentStructure(
                        structure.bodies(), structure.lists(), structure.tables(), structure.cells(),
                        new ReferenceContext(
                            structure.references().paragraphs(), targets, structure.references().scopes(),
                            structure.references().visuals(), structure.references().abstracts()
                        )
                    )
                )
            ), this.document().source(), this.document().span()
        );
    }

    private Optional<Path> path(String target) {
        boolean unsupported = target.contains(":") || target.contains("\n");
        if (unsupported) {
            return Optional.empty();
        }
        return Optional.of(this.document().input().resolveSibling(target).normalize());
    }

    private ReferenceDocument assessed(SafePath path) {
        SourceExpansion expansion = new SourceExpansion(this.repository(), path);
        Path relative = this.repository().root().relativize(path.value());
        ParsedMarkup parsed = new MarkupParse(expansion.source(), relative).performed();
        InlineMarkup markup = new InlineMarkup(
            new SourceScan(expansion.source(), new VerbatimRegions(expansion.source()).lines()),
            new ReferenceBoundaries(expansion.source(), List.of())
        );
        return new ReferenceDocument(
            relative, new NativeHeadings(expansion.source(), parsed.root(), parsed.attributes()).all(), markup.anchors()
        );
    }
}
