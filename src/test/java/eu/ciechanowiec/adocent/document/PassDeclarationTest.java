package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Reference;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Exact one-line pass-macro spans protect raw declarations without consuming following anchors.
 */
class PassDeclarationTest {

    private static final String REFERENCES = "\nxref:#ghost[the ghost]. xref:#after[after].\n";

    @ParameterizedTest
    @ValueSource(strings = {"quotes", "q", "attributes", "macros", "normal", "quotes,attributes"})
    void keepsRawPassContentsOutOfResolutionAndPreservesFollowingColumns(String selector, @TempDir Path root) {
        String ordinary = "Text [[ghost]] [[after]]\n";
        Document control = read(root, ordinary + REFERENCES);
        assertEquals(List.of("ghost", "after"), control.markup().anchors().stream().map(Anchor::id).toList());
        String protectedText = "Text pass:" + selector + "[text [[ghost]]] [[after]]\n";
        Document protectedDocument = read(root, protectedText + REFERENCES);
        assertEquals(List.of("after"), protectedDocument.markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(
            List.of(false, true), protectedDocument.markup().references().stream().map(Reference::resolved).toList()
        );
        Anchor after = protectedDocument.markup().anchors().getFirst();
        assertEquals(Path.of("document.adoc"), after.span().path());
        assertEquals(3, after.span().startLine());
        assertEquals(protectedText.indexOf("[[after]]") + 1, after.span().startColumn());
        assertEquals(
            List.of(true, true), read(root, ordinary + REFERENCES).markup().references().stream()
                .map(Reference::resolved).toList()
        );
    }

    @Test
    void stopsAtAnEmptyQualifiedMacrosOwnClosingBracket(@TempDir Path root) {
        Document document = read(root, "pass:quotes[] [[after]]\n");
        assertEquals(List.of("after"), document.markup().anchors().stream().map(Anchor::id).toList());
    }

    @Test
    void keepsTheNativeClosingBoundaryAfterEscapedBrackets() {
        String macro = "pass:quotes[text \\\\] still literal]";
        String following = " [[after]]";
        assertEquals(" ".repeat(macro.length()) + following, AnchorDeclarations.withoutPassthrough(macro + following));
    }

    private static Document read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }
}
