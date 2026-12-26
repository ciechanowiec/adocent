package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.BodyBlock;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ProseBody;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.asciidoctor.ast.StructuralNode;

/**
 * Direct body ownership and eligible prose of one native structural node.
 *
 * @param node     the native node whose direct content is read
 * @param context  shared source and language data
 * @param metadata native source-record positions excluded from prose obligations
 */
record NativeBody(StructuralNode node, ProseContext context, Set<Integer> metadata) {

    private static final Set<String> PROSE = Set.of("paragraph", "admonition");

    NativeBody {
        metadata = Set.copyOf(metadata);
    }

    /**
     * Keeps each direct block even when its content contributes no counted paragraphs.
     *
     * @return the body's ordered native boundaries and paragraph occurrences
     */
    ProseBody read() {
        return new ProseBody(
            this.node().getBlocks().stream()
                .map(child -> new NativeBody(child, this.context(), this.metadata()).block()).toList()
        );
    }

    /**
     * Reads eligible wording when this node is itself a prose paragraph.
     *
     * @return the paragraph without source-record metadata or empty wording
     */
    Optional<Paragraph> paragraph() {
        return Stream.of(this.node()).filter(child -> PROSE.contains(child.getContext()))
            .filter(child -> !this.metadata().contains(NodeSpan.reportedLine(child)))
            .map(child -> this.context().paragraph(this.context().spans().fragmentOf(child, NodeTree.linesOf(child))))
            .filter(paragraph -> !paragraph.text().isBlank()).findFirst();
    }

    /**
     * Identifies quotations whose content is outside ordinary prose and list obligations.
     *
     * @return whether the node carries a quotation or verse context or style
     */
    boolean quoted() {
        return Set.of("quote", "verse").contains(this.node().getContext())
            || Optional.ofNullable(this.node().getStyle()).filter(style -> Set.of("quote", "verse").contains(style))
                .isPresent();
    }

    /*
     * An admonition written as a paragraph, such as NOTE: followed by its text, renders the same box
     * as the delimited block, so like that block it holds no body paragraph of its section.
     */
    private boolean aside() {
        return this.quoted() || "admonition".equals(this.node().getContext());
    }

    private BodyBlock block() {
        return new BodyBlock(this.node().getContext(), this.aside() ? List.of() : this.direct().toList());
    }

    private Stream<BodyParagraph> direct() {
        if (PROSE.contains(this.node().getContext())) {
            SourceFragment fragment = ReferenceProse.extent(
                this.context().spans().fragmentOf(this.node(), NodeTree.linesOf(this.node())),
                NodeTree.linesOf(this.node())
            );
            return this.paragraph().stream().map(paragraph -> ReferenceProse.occurrence(paragraph, fragment));
        }
        return Stream.of(this.node()).filter(child -> "olist".equals(child.getContext()))
            .flatMap(NodeTree::itemsOf).filter(item -> !this.metadata().contains(NodeSpan.reportedLine(item.node())))
            .flatMap(
                raw -> new ListItems(this.context()).header(raw).stream()
                    .map(
                        paragraph -> ReferenceProse.occurrence(
                            paragraph, ReferenceProse.extent(
                                this.context().spans().fragmentOf(raw.node(), raw.source().lines().toList()),
                                raw.source().lines().toList()
                            )
                        )
                    )
            );
    }
}
