package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The callouts of code keep the numbers that tie each marker to its note.
 */
class NumberedCalloutsTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String SOURCE = """
        = Callouts

        [source,java]
        ----
        int a = 1; // <1>
        int b = 2; // <2>
        int c = a; // <1>
        ----
        .Notes on the code
        <1> First note.
        <2> Second note.
        +
        More on the second note.

        [source,text]
        ----
        again <1>
        ----
        <1> The numbering starts again.
        """;

    @Test
    void writesEveryMarkerAsTheNumberOfTheNoteThatNamesIt(@TempDir Path root) {
        String numbered = NumberedCallouts.applied(rendered(root));
        assertTrue(numbered.contains("int a = 1; (1)\nint b = 2; (2)\nint c = a; (1)</programlisting>"), numbered);
        assertTrue(numbered.contains("again (1)</programlisting>"), numbered);
        assertFalse(numbered.contains("<co "), numbered);
    }

    @Test
    void writesEveryNoteAsParagraphsOpeningWithItsNumberAndKeepsTheTitle(@TempDir Path root) {
        String numbered = NumberedCallouts.applied(rendered(root));
        assertTrue(
            numbered.contains(
                "<simpara><anchor xml:id=\"adocentlabel1\"/><emphasis>Notes on the code</emphasis></simpara>"
            ),
            numbered
        );
        assertTrue(numbered.contains("<para>(1) First note.</para>"), numbered);
        assertTrue(numbered.contains("<para>(2) Second note.</para>\n<simpara>More on the second note.</simpara>"));
        assertTrue(numbered.contains("<para>(1) The numbering starts again.</para>"), numbered);
        assertFalse(numbered.contains("<callout"), numbered);
        assertFalse(numbered.contains("</callout"), numbered);
    }

    @Test
    void keepsTheIdentityOfAListOnItsFirstParagraphSoThatAReferenceReachesIt(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath path = workspace.written(
            "identities.adoc", """
                = Identities

                See <<untitled>> and <<titled>>.

                ----
                one <1>
                ----
                [[untitled]]
                <1> The untitled note.

                ----
                two <1>
                ----
                [[titled]]
                .Titled notes
                <1> The titled note.
                """
        );
        String numbered = NumberedCallouts.applied(
            EmphasizedBlockLabels.applied(
                new DocbookText(
                    new SourceDocument(path), new CitationTree(new CitationReading(workspace.parsed(path)))
                ).rendered()
            )
        );
        assertTrue(numbered.contains("<para><anchor xml:id=\"untitled\"/>(1) The untitled note.</para>"), numbered);
        assertTrue(
            numbered.contains("<simpara><anchor xml:id=\"titled\"/><anchor xml:id=\"adocentlabel1\"/>"), numbered
        );
        assertTrue(numbered.contains("<para>(1) The titled note.</para>"), numbered);
    }

    @Test
    void leavesAMarkerNoNoteNamesForTheWriterToDrop() {
        String docbook = "<programlisting>x <co xml:id=\"CO9-1\"/></programlisting>";
        assertEquals(docbook, NumberedCallouts.applied(docbook));
    }

    @Test
    void keepsTheNumbersInTheCodeAndTheNotesOfARealConversion(@TempDir Path root) {
        String xml = new ConversionFixture(root, "numbered-callouts").formatted().text(DOCUMENT);
        List<String> texts = CodeBlockArea.in(xml).stream().map(CodeBlockArea::text).filter(text -> !text.isEmpty())
            .toList();
        assertTrue(texts.contains("Notes on the code"), texts.toString());
        assertTrue(texts.contains("(1) First note."), texts.toString());
        assertTrue(texts.contains("(2) Second note."), texts.toString());
        assertTrue(
            texts.stream().anyMatch(text -> text.contains("int a = 1; (1)\nint b = 2; (2)\nint c = a; (1)")), texts
                .toString()
        );
    }

    private static String rendered(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath path = workspace.written("callouts.adoc", SOURCE);
        return EmphasizedBlockLabels.applied(
            new DocbookText(
                new SourceDocument(path), new CitationTree(new CitationReading(workspace.parsed(path)))
            ).rendered()
        );
    }
}
