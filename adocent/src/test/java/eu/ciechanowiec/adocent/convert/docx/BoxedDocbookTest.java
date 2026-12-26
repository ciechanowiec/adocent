package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.box.BoxBoundary;
import eu.ciechanowiec.adocent.convert.docx.box.BoxLook;
import eu.ciechanowiec.adocent.convert.docx.box.ExampleRole;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Native example roles survive preparation independently of captions, filenames and displayed text.
 */
class BoxedDocbookTest {

    private static final String SOURCE = """
        = Arbitrary document

        [.other.bad-example.good-example]
        .A translated caption
        ====
        First paragraph.

        Second paragraph with https://example.com[a link].
        ====

        [.good-example]
        ====
        Correct content.
        ====

        .Good example
        ====
        Ordinary unmarked example.
        ====

        [source,asciidoc]
        ----
        [.bad-example]
        ====
        Displayed source.
        ====
        ----
        """;

    @Test
    void marksOnlyActualRolesAndKeepsTheirContentAndTitles(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath path = workspace.written("unrelated-name.adoc", SOURCE);
        String original = new DocbookText(
            new SourceDocument(path), new CitationTree(new CitationReading(workspace.parsed(path)))
        ).rendered();
        BoxedDocbook prepared = BoxedDocbook.in(original);
        assertEquals(
            Stream.of("bad-example", "good-example").map(role -> ExampleRole.in(role).orElseThrow().look()).toList(),
            prepared.boundaries().stream().map(BoxBoundary::look).toList()
        );
        assertEquals(List.of(true, false), prepared.boundaries().stream().map(BoxBoundary::titled).toList());
        assertTrue(prepared.text().contains("Second paragraph with <link"), prepared.text());
        assertTrue(prepared.text().contains("Ordinary unmarked example."), prepared.text());
        assertTrue(prepared.text().contains("[.bad-example]\n====\nDisplayed source."), prepared.text());
        assertTrue(prepared.text().indexOf("A translated caption") < prepared.text().indexOf("adocentbox0start"));
        assertTrue(prepared.text().indexOf("adocentbox0end") < prepared.text().indexOf("Correct content."));
    }

    @Test
    void leavesDocumentsWithoutRecognizedExamplesByteIdentical() {
        String original = document("<example role=\"unknown\"><simpara>Good example</simpara></example>");
        BoxedDocbook prepared = BoxedDocbook.in(original);
        assertEquals(original, prepared.text());
        assertTrue(prepared.boundaries().isEmpty());
    }

    @Test
    void keepsAuthorAnchorsDistinctAndRetainsNestedExamples() {
        String original = document(
            "<example role=\"bad-example\" xml:id=\"adocentboxx\">"
                + "<simpara>Outer.</simpara><example role=\"good-example\"><simpara>Inner.</simpara>"
                + "</example></example><!-- <example role=\"good-example\"/> -->"
        );
        BoxedDocbook prepared = BoxedDocbook.in(original);
        assertEquals(2, prepared.boundaries().size());
        assertEquals("adocentboxxx0start", prepared.boundaries().getFirst().opening());
        assertTrue(prepared.text().contains("xml:id=\"adocentboxx\""), prepared.text());
        assertFalse(prepared.boundaries().getFirst().titled());
    }

    @Test
    void rejectsUnbalancedExampleDelimiters() {
        assertThrows(FailedRunException.class, () -> BoxedDocbook.in(document("<example>")));
        assertThrows(FailedRunException.class, () -> BoxedDocbook.in(document("</example>")));
    }

    @Test
    void refusesAnAdmonitionCarryingNoLabelAndAClosingOfAnotherElement() {
        assertThrows(
            FailedRunException.class, () -> BoxedDocbook.in(document("<note><simpara>Bare.</simpara></note>"))
        );
        assertThrows(
            FailedRunException.class,
            () -> BoxedDocbook.in(document("<tip role=\"adocent-admonition-\"><simpara>Crossed.</simpara></warning>"))
        );
        assertThrows(FailedRunException.class, () -> BoxedDocbook.in(document("<tip role=\"adocent-admonition-\">")));
    }

    @Test
    void marksASidebarAroundItsElementSoThatItsTitleStandsInTheBox() {
        BoxedDocbook prepared = BoxedDocbook.in(
            document("<sidebar xml:id=\"aside\"><title>Aside</title><simpara>Text.</simpara></sidebar>")
        );
        assertEquals(List.of(BoxLook.sidebar()), prepared.boundaries().stream().map(BoxBoundary::look).toList());
        assertTrue(
            prepared.text().contains(
                "<simpara><anchor xml:id=\"adocentbox0start\"/></simpara><sidebar xml:id=\"aside\"><title>Aside"
                    + "</title><simpara>Text.</simpara></sidebar><simpara><anchor xml:id=\"adocentbox0end\"/></simpara>"
            ), prepared.text()
        );
    }

    @Test
    void ignoresAdmonitionMarkupInsideCommentsAndCdata() {
        String original = document(
            "<!-- <note> --><programlisting><![CDATA[<warning role=\"x\">]]></programlisting>"
        );
        assertEquals(original, BoxedDocbook.in(original).text());
    }

    @Test
    void preservesNamedEntitiesAndIgnoresCommentAndCdataMarkup() {
        String content = "<simpara>A&nbsp;B &copy; &amp; &#160; &lt;example&gt;.</simpara>"
            + "<!-- <example role=\"bad-example\"> -->"
            + "<![CDATA[<example role=\"good-example\">]]>";
        String original = document("<informalexample role=\"good-example\">" + content + "</informalexample>");
        BoxedDocbook marked = BoxedDocbook.in(original);
        String stripped = marked.text().replaceAll("<simpara><anchor xml:id=\"adocentbox[^\"]+\"/></simpara>", "");
        assertEquals(original, stripped);
        assertEquals(1, marked.boundaries().size());
    }

    private static String document(String content) {
        return "<article xmlns=\"http://docbook.org/ns/docbook\">" + content + "</article>";
    }
}
