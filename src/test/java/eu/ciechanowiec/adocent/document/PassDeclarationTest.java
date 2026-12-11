package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Reference;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
        ParsedDocument control = read(root, ordinary + REFERENCES);
        assertEquals(
            List.of("ghost", "after"), control.document().markup().anchors().stream().map(Anchor::id).toList()
        );
        String protectedText = "Text pass:" + selector + "[text [[ghost]]] [[after]]\n";
        ParsedDocument protectedDocument = read(root, protectedText + REFERENCES);
        assertEquals(
            List.of("after"), protectedDocument.document().markup().anchors().stream().map(Anchor::id).toList()
        );
        assertEquals(
            List.of(false, true), protectedDocument.document().markup().references().stream().map(Reference::resolved)
                .toList()
        );
        Anchor after = protectedDocument.document().markup().anchors().getFirst();
        assertEquals(Path.of("document.adoc"), after.span().path());
        assertEquals(3, after.span().startLine());
        assertEquals(protectedText.indexOf("[[after]]") + 1, after.span().startColumn());
        assertEquals(
            List.of(true, true), read(root, ordinary + REFERENCES).document().markup().references().stream()
                .map(Reference::resolved).toList()
        );
    }

    @Test
    void leavesAListContinuationMarkerOutOfConstrainedPassthrough() {
        String written = "+\nThe pool holds ten.footnote:pool[<<manual>>, page 3: \"+~10 connections+\".]";
        assertEquals(written.indexOf("footnote:"), AnchorDeclarations.withoutPassthrough(written).indexOf("footnote:"));
    }

    @Test
    void stopsAtAnEmptyQualifiedMacrosOwnClosingBracket(@TempDir Path root) {
        ParsedDocument document = read(root, "pass:quotes[] [[after]]\n");
        assertEquals(List.of("after"), document.document().markup().anchors().stream().map(Anchor::id).toList());
    }

    @Test
    void keepsTheNativeClosingBoundaryAfterEscapedBrackets() {
        String macro = "pass:quotes[text \\\\] still literal]";
        String following = " [[after]]";
        assertEquals(" ".repeat(macro.length()) + following, AnchorDeclarations.withoutPassthrough(macro + following));
    }

    private static ParsedDocument read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }
}
