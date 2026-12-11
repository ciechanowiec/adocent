package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.drawing.DrawingShape;
import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.line.SourceContexts;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.BlockKind;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.HighlightError;
import eu.ciechanowiec.adocent.facts.parse.LanguageSupport;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the verbatim blocks of a document.
 *
 * <p>A verbatim block is placed by its content rather than by its delimiter, because the parser
 * reports a delimited block at the line the delimiter stands on while a finding about the block has
 * to point at the content inside it.
 *
 * <p>Placing a block reads what every line of the document is, which is one sweep of the whole
 * document. A reader of one block at a time is handed the sweep made once for the document, so that
 * the blocks of a document cost one sweep between them rather than one each.
 *
 * @param spans    the finder of the sources a node was written in
 * @param contexts what every line of the sources is, in the order they are written
 */
record Blocks(NodeSpan spans, List<SourceContext> contexts) {

    private static final Map<String, BlockKind> KINDS = Map.of(
        "listing", BlockKind.LISTING, "literal", BlockKind.LITERAL
    );

    Blocks {
        contexts = List.copyOf(contexts);
    }

    /**
     * Sweeps the sources once to read the blocks of a document.
     *
     * @param spans the finder of the sources a node was written in
     */
    Blocks(NodeSpan spans) {
        this(spans, new SourceContexts(spans.source()).lines());
    }

    /**
     * Gathers every verbatim block among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the verbatim blocks with their native origins, in the order they are written
     */
    List<ReadBlock> from(Collection<StructuralNode> nodes) {
        return nodes.stream()
            .flatMap(node -> kind(node).map(kind -> this.block(node, kind, this.contexts())).stream())
            .toList();
    }

    private static Optional<BlockKind> kind(ContentNode node) {
        return Optional.ofNullable(KINDS.get(node.getContext()));
    }

    private static boolean delimiter(SourceContext context) {
        String text = context.written().text();
        String own = context.inTable() ? text.replaceFirst("^[\\d.+*^<>v]*a?\\|", "") : text;
        return own.matches("^(?:-{4,}|\\.{4,}|`{3,}.*)$");
    }

    private ReadBlock block(StructuralNode node, BlockKind kind, List<SourceContext> contexts) {
        List<String> lines = NodeTree.linesOf(node);
        int reported = NodeSpan.reportedLine(node);
        int first = !lines.isEmpty() && delimiter(contexts.get(reported - 1))
            ? reported + 1 : this.spans().fragmentOf(node, lines).firstLine();
        int count = Math.min(lines.size(), this.spans().source().count() - first + 1);
        SourceFragment fragment = new SourceFragment(
            this.spans().source(), first, 1, Math.max(1, count),
            this.spans().source().at(first + Math.max(1, count) - 1).text().length()
        );
        List<String> written = IntStream.range(0, count)
            .mapToObj(index -> this.spans().source().at(fragment.firstLine() + index).text()).toList();
        Optional<BlockOrigin> origin = Optional.ofNullable(node.getSourceLocation())
            .filter(cursor -> cursor.getLineNumber() > 0 && count > 0)
            .map(
                _ -> new BlockOrigin(
                    fragment.firstLine(), new DrawingShape(written, Optional.ofNullable(node.getTitle())).recognised(),
                    Optional.ofNullable(node.getStyle()), language(node), new NativeBlockContent(node).read(),
                    highlighting(node)
                )
            );
        return new ReadBlock(
            new Block(
                kind, Optional.ofNullable(node.getAttribute("language")).map(String::valueOf), written, fragment.span()
            ),
            origin
        );
    }

    private static Optional<LanguageSupport> language(ContentNode node) {
        return Optional.ofNullable(node.getAttribute("adocent-language-support"))
            .filter(LanguageSupport.class::isInstance).map(LanguageSupport.class::cast)
            .filter(fact -> fact.language().equals(node.getAttribute("language")));
    }

    private static Optional<HighlightError> highlighting(ContentNode node) {
        return Optional.ofNullable(node.getAttribute("adocent-highlight-error"))
            .filter(HighlightError.class::isInstance).map(HighlightError.class::cast);
    }
}
