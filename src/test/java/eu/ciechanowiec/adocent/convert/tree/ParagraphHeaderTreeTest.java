package eu.ciechanowiec.adocent.convert.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Export marking preserves the native ownership used to recognize paragraph headers.
 */
class ParagraphHeaderTreeTest {

    private static final String HEADER = "adocent-paragraph-header";

    private static final String BODY = "\n+\nExplanation 3 begins here.\n";

    @ParameterizedTest
    @ValueSource(strings = {"*Reason 3*", "**Reason 3**", "[[reason]]*Reason 3*"})
    void marksRecognizedStandaloneHeaders(String header, @TempDir Path root) {
        assertEquals(List.of(true), marked(root, ". " + header + BODY));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". Reason 3", "* *Reason 3*", ". *Reason 3* Explanation 3 begins here.",
            ". *Reason 3*\nExplanation 3 begins here."
        }
    )
    void leavesOrdinaryListItemsUnmarked(String item, @TempDir Path root) {
        assertEquals(List.of(false), marked(root, item + BODY));
    }

    @Test
    void keepsRepeatedIncludeOwnershipSeparate(@TempDir Path root) {
        ConvertWorkspace.at(root).written("header.adoc", ". *Reason 3*\n");
        String source = "include::header.adoc[]" + BODY + "\n== Next\n\ninclude::header.adoc[]\n";
        assertEquals(List.of(true, false), marked(root, source));
    }

    @Test
    void marksHeadersInsideATableCell(@TempDir Path root) {
        assertEquals(List.of(true), marked(root, "[cols=\"a\"]\n|===\n|. *Reason 3*" + BODY + "|===\n"));
    }

    private static Stream<StructuralNode> nodes(StructuralNode node) {
        Stream<StructuralNode> children = node.getBlocks().stream().flatMap(ParagraphHeaderTreeTest::nodes);
        Stream<StructuralNode> cells = node instanceof Table table
            ? Stream.of(table.getHeader(), table.getBody(), table.getFooter()).flatMap(List::stream)
                .flatMap(row -> row.getCells().stream())
                .flatMap(cell -> Optional.ofNullable(cell.getInnerDocument()).stream())
                .flatMap(ParagraphHeaderTreeTest::nodes)
            : Stream.empty();
        return Stream.concat(Stream.of(node), Stream.concat(children, cells));
    }

    private static List<Boolean> marked(Path root, String body) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written("= Notes\n\n" + body);
        Options options = Options.builder().sourcemap(true).safe(SafeMode.UNSAFE).baseDir(root.toFile()).build();
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            Document document = engine.loadFile(input.value().toFile(), options);
            ParagraphHeaderTree.mark(document);
            return nodes(document).filter(ListItem.class::isInstance).map(node -> node.hasAttribute(HEADER)).toList();
        }
    }
}
