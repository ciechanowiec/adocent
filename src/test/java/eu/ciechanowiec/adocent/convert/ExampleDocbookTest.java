package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Native example roles survive preparation independently of captions, filenames and displayed text.
 */
class ExampleDocbookTest {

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
        ExampleDocbook prepared = ExampleDocbook.in(original);
        assertEquals(
            List.of("bad-example", "good-example"),
            prepared.boundaries().stream().map(boundary -> boundary.role().name()).toList()
        );
        assertEquals(List.of(true, false), prepared.boundaries().stream().map(ExampleBoundary::titled).toList());
        assertTrue(prepared.text().contains("Second paragraph with <link"), prepared.text());
        assertTrue(prepared.text().contains("Ordinary unmarked example."), prepared.text());
        assertTrue(prepared.text().contains("[.bad-example]\n====\nDisplayed source."), prepared.text());
        assertTrue(prepared.text().indexOf("A translated caption") < prepared.text().indexOf("adocentbox0start"));
        assertTrue(prepared.text().indexOf("adocentbox0end") < prepared.text().indexOf("Correct content."));
    }

    @Test
    void leavesDocumentsWithoutRecognizedExamplesByteIdentical() {
        String original = document("<example role=\"unknown\"><simpara>Good example</simpara></example>");
        ExampleDocbook prepared = ExampleDocbook.in(original);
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
        ExampleDocbook prepared = ExampleDocbook.in(original);
        assertEquals(2, prepared.boundaries().size());
        assertEquals("adocentboxxx0start", prepared.boundaries().getFirst().opening());
        assertTrue(prepared.text().contains("xml:id=\"adocentboxx\""), prepared.text());
        assertFalse(prepared.boundaries().getFirst().titled());
    }

    @Test
    void rejectsUnbalancedExampleDelimiters() {
        assertThrows(FailedRunException.class, () -> ExampleDocbook.in(document("<example>")));
        assertThrows(FailedRunException.class, () -> ExampleDocbook.in(document("</example>")));
    }

    @Test
    void preservesNamedEntitiesAndIgnoresCommentAndCdataMarkup() {
        String content = "<simpara>A&nbsp;B &copy; &amp; &#160; &lt;example&gt;.</simpara>"
            + "<!-- <example role=\"bad-example\"> -->"
            + "<![CDATA[<example role=\"good-example\">]]>";
        String original = document("<informalexample role=\"good-example\">" + content + "</informalexample>");
        ExampleDocbook marked = ExampleDocbook.in(original);
        String stripped = marked.text().replaceAll("<simpara><anchor xml:id=\"adocentbox[^\"]+\"/></simpara>", "");
        assertEquals(original, stripped);
        assertEquals(1, marked.boundaries().size());
    }

    private static String document(String content) {
        return "<article xmlns=\"http://docbook.org/ns/docbook\">" + content + "</article>";
    }
}
