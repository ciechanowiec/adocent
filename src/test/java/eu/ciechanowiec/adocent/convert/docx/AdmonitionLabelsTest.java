package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The label of each admonition reaches the DocBook of the DOCX route as the paragraph that opens its box.
 */
class AdmonitionLabelsTest {

    private static final String KINDS = """
        = Kinds

        NOTE: An inline note.

        [WARNING]
        A delimited warning paragraph.

        [TIP]
        ====
        A compound tip.
        ====

        IMPORTANT: An important paragraph.

        CAUTION: A caution paragraph.
        """;

    private static final Pattern LABEL = Pattern.compile(
        "<simpara><emphasis role=\"strong\">([^<]*)</emphasis></simpara>"
    );

    @ParameterizedTest
    @CsvSource(
        {
            "kinds.adoc,Note Warning Tip Important Caution",
            "kinds.pl.adoc,Uwaga Ostrzeżenie Wskazówka Ważne Przestroga"
        }
    )
    void opensEveryKindWithTheLabelOfTheDocumentLanguage(
        String name, String expected, @TempDir Path root
    ) {
        BoxedDocbook prepared = prepared(root, name, KINDS);
        assertEquals(List.of(expected.split(" ")), labels(prepared.text()));
        assertEquals(
            List.of("19407C", "BF6900", "111111", "BF0000", "BF3400"),
            prepared.boundaries().stream().map(boundary -> boundary.look().color()).toList()
        );
        assertTrue(prepared.boundaries().stream().allMatch(boundary -> boundary.look().ruled()));
        assertTrue(prepared.boundaries().stream().allMatch(boundary -> boundary.look().labelled()));
        assertFalse(prepared.text().contains("adocent-admonition"), prepared.text());
    }

    @Test
    void placesTheLabelBetweenTheOpeningMarkerAndTheElementAndTheClosingMarkerAfterIt(@TempDir Path root) {
        String text = prepared(root, "kinds.adoc", KINDS).text();
        assertTrue(
            text.contains(
                "<simpara><anchor xml:id=\"adocentbox1start\"/></simpara>"
                    + "<simpara><emphasis role=\"strong\">Warning</emphasis></simpara><warning>"
            ), text
        );
        assertTrue(text.contains("</warning><simpara><anchor xml:id=\"adocentbox1end\"/></simpara>"), text);
    }

    @Test
    void followsTheCaptionOfTheBlockBeforeTheCaptionOfTheDocument(@TempDir Path root) {
        BoxedDocbook prepared = prepared(
            root, "captions.adoc", """
                = Captions
                :warning-caption: Danger
                :tip-caption: R&D

                WARNING: The document names this kind.

                [WARNING,caption="Stop"]
                The block names itself.

                [NOTE,caption="Remember <this>"]
                The block names itself in markup characters.

                TIP: An escaped document caption.
                """
        );
        assertEquals(List.of("Danger", "Stop", "Remember &lt;this&gt;", "R&amp;D"), labels(prepared.text()));
    }

    @Test
    void leavesAnAdmonitionWhoseKindHasNoCaptionUnlabelledButRuled(@TempDir Path root) {
        BoxedDocbook prepared = prepared(
            root, "unlabelled.adoc", """
                = Unlabelled
                :caution-caption!:

                CAUTION: A caution with no label.
                """
        );
        assertEquals(List.of(), labels(prepared.text()));
        assertFalse(prepared.boundaries().getFirst().look().labelled());
        assertTrue(prepared.boundaries().getFirst().look().ruled());
    }

    @Test
    void findsAdmonitionsInListsTableCellsDescriptionsAndOtherBlocks(@TempDir Path root) {
        BoxedDocbook prepared = prepared(
            root, "nested.adoc", """
                = Nested

                * An item.
                +
                NOTE: In a list item.

                [cols="1a,1"]
                |===
                |
                TIP: In a table cell.
                |Beside it.
                |===

                Term:: A description.
                +
                IMPORTANT: In a description.

                [.good-example]
                ====
                CAUTION: In an example.
                ====
                """
        );
        assertEquals(List.of("Note", "Tip", "Important", "Caution"), labels(prepared.text()));
        assertEquals(5, prepared.boundaries().size());
    }

    @Test
    void keepsTheIdentityAndRolesTheAuthorGave(@TempDir Path root) {
        String text = prepared(
            root, "roles.adoc", """
                = Roles

                [[gate]]
                [WARNING.urgent.loud]
                The gate is open.

                [[bare]]
                NOTE: No roles of its own.
                """
        ).text();
        assertTrue(text.contains("<warning xml:id=\"gate\" role=\"urgent loud\">"), text);
        assertTrue(text.contains("<note xml:id=\"bare\">"), text);
    }

    @Test
    void readsAndRemovesOnlyTheLastCarriedLabel() {
        assertEquals(Optional.of("Wa"), AdmonitionLabels.label("adocent-admonition-zz first adocent-admonition-5761"));
        assertEquals(Optional.of(""), AdmonitionLabels.label("adocent-admonition-"));
        assertEquals(Optional.empty(), AdmonitionLabels.label("urgent xadocent-admonition-57"));
        assertEquals("first last", AdmonitionLabels.without("adocent-admonition-57 first  last adocent-admonition-"));
    }

    private static BoxedDocbook prepared(Path root, String name, String source) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath path = workspace.written(name, source);
        return BoxedDocbook.in(
            new DocbookText(
                new SourceDocument(path),
                new AdmonitionLabels(new CitationTree(new CitationReading(workspace.parsed(path))))
            ).rendered()
        );
    }

    private static List<String> labels(String text) {
        return LABEL.matcher(text).results().map(found -> found.group(1)).toList();
    }
}
