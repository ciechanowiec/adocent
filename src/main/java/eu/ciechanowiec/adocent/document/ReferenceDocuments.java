package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.DocumentStructure;
import eu.ciechanowiec.adocent.facts.NativeFacts;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ReferenceContext;
import eu.ciechanowiec.adocent.facts.ReferenceDocument;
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
 * @param parsed     the already parsed input and its native facts
 */
record ReferenceDocuments(ProjectRepository repository, ParsedDocument parsed) {

    /**
     * Adds target facts while keeping the current document's original parse and source contexts.
     *
     * @return the same input model with its independently supplied targets assessed
     */
    ParsedDocument attached() {
        Document document = this.parsed().document();
        NativeFacts facts = this.parsed().facts();
        DocumentStructure structure = facts.structure();
        List<ReferenceDocument> targets = document.markup().references().stream()
            .map(reference -> reference.target().split("#", -1)[0])
            .filter(path -> path.endsWith(".adoc"))
            .flatMap(path -> this.path(path).stream()).distinct()
            .filter(path -> !path.equals(document.input()))
            .flatMap(path -> this.repository().verified(this.repository().root().resolve(path)).stream())
            .filter(path -> Files.isRegularFile(path.value())).map(this::assessed).toList();
        DocumentStructure attached = new DocumentStructure(
            structure.bodies(), structure.lists(), structure.tables(), structure.cells(),
            new ReferenceContext(
                structure.references().paragraphs(), targets, structure.references().scopes(),
                structure.references().visuals(), structure.references().abstracts()
            ), structure.anchors(), structure.descriptionTerms()
        );
        return new ParsedDocument(
            document, new NativeFacts(facts.sourceRecords(), facts.headings(), facts.blocks(), attached),
            this.parsed().wording(), this.parsed().sourceLanguage()
        );
    }

    private Optional<Path> path(String target) {
        boolean unsupported = target.contains(":") || target.contains("\n");
        if (unsupported) {
            return Optional.empty();
        }
        return Optional.of(this.parsed().document().input().resolveSibling(target).normalize());
    }

    private ReferenceDocument assessed(SafePath path) {
        DocumentSource source = new SourceExpansion(this.repository(), path).written().source();
        Path relative = this.repository().root().relativize(path.value());
        ParsedMarkup target = new MarkupParse(source, relative).performed();
        InlineMarkup markup = new InlineMarkup(
            new SourceScan(source, new VerbatimRegions(source).lines()), new ReferenceBoundaries(source, List.of())
        );
        return new ReferenceDocument(
            relative, new NativeHeadings(source, target.root(), target.attributes()).all(), markup.anchors()
        );
    }
}
