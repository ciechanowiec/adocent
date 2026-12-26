package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.List;
import java.util.Optional;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the sections of a document as the tree they are written as.
 *
 * <p>A heading is read from the sources rather than from the parsed title, because the parsed title
 * has already been converted and a heading carrying any inline markup would come back as markup of
 * the output format instead of as the wording that was written.
 *
 * @param context what every piece of body prose is built with
 * @param anchors the anchors declared anywhere in the document
 */
record Sections(ProseContext context, List<Anchor> anchors) {

    /**
     * Copies the anchors so that the sections stay the sections they were built from.
     */
    Sections {
        anchors = List.copyOf(anchors);
    }

    /**
     * Gathers the sections written directly under one node.
     *
     * @param node the node whose sections are gathered
     * @return the sections, in the order they are written
     */
    List<Section> under(StructuralNode node) {
        return node.getBlocks().stream()
            .filter(child -> "section".equals(child.getContext()))
            .map(this::section)
            .toList();
    }

    @Override
    public List<Anchor> anchors() {
        return List.copyOf(this.anchors);
    }

    private Section section(StructuralNode node) {
        SourceFragment fragment = this.heading(node);
        String heading = this.context().attributes().filled(fragment.raw());
        return new Section(
            heading,
            new Sentence(heading, fragment.spanOf(0, fragment.raw().length())),
            node.getLevel(),
            this.anchorOf(node),
            this.under(node),
            new Paragraphs(this.context()).from(node.getBlocks()),
            fragment.span()
        );
    }

    private SourceFragment heading(StructuralNode node) {
        int reported = NodeSpan.reportedLine(node);
        String line = this.context().spans().source().at(reported).text();
        return this.context().spans().fragment(reported, List.of(line.replaceFirst("^=+\\s*", "")), 1);
    }

    private Optional<Anchor> anchorOf(ContentNode node) {
        String declared = node.getId();
        return this.anchors().stream().filter(anchor -> anchor.id().equals(declared)).findFirst();
    }
}
