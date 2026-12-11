package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.expansion.SourceExpansion;
import eu.ciechanowiec.adocent.document.inline.InlineMarkup;
import eu.ciechanowiec.adocent.document.inline.ReferenceBoundaries;
import eu.ciechanowiec.adocent.document.inline.SourceScan;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.document.tree.NativeHeadings;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.ReferenceDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.List;

/**
 * One safe local AsciiDoc destination of a reference, read for the headings and anchors a reference
 * into it may name.
 *
 * <p>The destination is read on its own, with no recursive reference traversal of its own references.
 *
 * @param repository the containing repository
 * @param path       the verified destination
 */
record ReferenceTarget(ProjectRepository repository, SafePath path) {

    /**
     * Reads the destination.
     *
     * @return the destination's path relative to the repository, its headings and its anchors
     */
    ReferenceDocument assessed() {
        DocumentSource source = new SourceExpansion(this.repository(), this.path()).written().source();
        Path relative = this.repository().root().relativize(this.path().value());
        ParsedMarkup target = new MarkupParse(source, relative).performed();
        return new ReferenceDocument(
            relative, new NativeHeadings(source, target.root(), target.attributes()).all(), anchors(source)
        );
    }

    private static List<Anchor> anchors(DocumentSource source) {
        return new InlineMarkup(
            new SourceScan(source, new VerbatimRegions(source).lines()), new ReferenceBoundaries(source, List.of())
        ).anchors();
    }
}
