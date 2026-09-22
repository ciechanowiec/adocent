package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.BibliographyEntry;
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
 * Native declarations, source candidates and displayed source records have separate identities.
 */
class DeclarationBoundaryTest {

    private static final String SECTION = "[[sources]]\n== Sources\n\n";

    private static final String FIELDS = """
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email
        """;

    @ParameterizedTest
    @ValueSource(strings = {"żółć-źródła", "żółć-źródła", "annual.report:2026"})
    void preservesNativeIdentifierSpellingAndExactResolution(String identifier, @TempDir Path root) {
        Document document = read(
            root, SECTION + ". [[" + identifier + ",Record]]_Record_\n" + FIELDS
                + "\nxref:#" + identifier + "[Record]\n"
        );
        assertEquals(List.of("sources", identifier), document.markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(
            List.of(identifier), document.markup().bibliography().stream().map(entry -> entry.anchor().id()).toList()
        );
        assertEquals(List.of(true), document.markup().references().stream().map(Reference::resolved).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Record, annual", "Record [Draft] edition"})
    void keepsCommasAndSingleClosingBracketsInReferenceLabels(String label, @TempDir Path root) {
        Document document = read(root, SECTION + ". [[record," + label + "]]_" + label + "_\n" + FIELDS);
        assertEquals(List.of(label), document.markup().bibliography().stream().map(BibliographyEntry::label).toList());
        assertEquals(label, document.markup().anchors().getLast().referenceText().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[[record,]]", "[[2026-record,Record]]", "[[,Record]]", "[[record name,Record]]", "[[record,Record]"}
    )
    void keepsMalformedSourceMetadataMaskedWithoutInventingAnAnchor(String declaration, @TempDir Path root) {
        Document document = read(root, SECTION + ". " + declaration + "_Record_\n" + FIELDS);
        assertEquals(List.of("sources"), document.markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(List.of(), document.markup().bibliography());
        String wording = new AuthorWording(document.source()).text();
        assertFalse(wording.contains("Title::"), wording);
        assertFalse(wording.contains("By::"), wording);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[record]]", "[[record, ]]", "[[record, ]]", "[[record, ]]"})
    void keepsRealDeclarationsWithMissingOrBlankLabelsInTheSchemaPath(String declaration, @TempDir Path root) {
        Document document = read(root, SECTION + ". " + declaration + "_Record_\n" + FIELDS);
        assertEquals(List.of("sources", "record"), document.markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(1, document.markup().bibliography().size());
        assertEquals("", document.markup().bibliography().getFirst().label());
    }

    @Test
    void doesNotEquateDifferentUnicodeNormalizations(@TempDir Path root) {
        Document document = read(root, "[[żółć]]Text.\n\nxref:#żółć[Text]\n");
        assertEquals(List.of("żółć"), document.markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(List.of(false), document.markup().references().stream().map(Reference::resolved).toList());
    }

    @Test
    void bindsEachEntryToItsOwnDeclarationOccurrence(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("second.adoc", ". [[record,Second]]_Second_\n" + FIELDS);
        Document document = read(
            root, SECTION + ". [[record,First]]_First_\n" + FIELDS
                + "\ninclude::second.adoc[]\n"
        );
        List<BibliographyEntry> entries = document.markup().bibliography();
        assertEquals(
            List.of("First", "Second"), entries.stream().map(entry -> entry.anchor().referenceText().orElseThrow())
                .toList()
        );
        assertEquals(Path.of("second.adoc"), entries.getLast().anchor().span().path());
        assertEquals(1, entries.getLast().anchor().span().startLine());
        assertEquals(3, entries.getLast().anchor().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"\\[[shown,Shown]]", "+[[shown,Shown]]+", "+++[[shown,Shown]]+++", "[[[shown]]]",
            "// [[shown,Shown]]"}
    )
    void doesNotResolveEscapedProtectedTripleOrCommentedDeclarations(String shown, @TempDir Path root) {
        assertEquals(List.of(), read(root, shown + "\n").markup().anchors());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "++[[shown,Shown]]++", "word++[[shown,Shown]]++word", "word+++[[shown,Shown]]+++word",
            "pass:[[[shown]]]", "$$[[shown,Shown]]$$", "\\++[[shown,Shown]]++"
        }
    )
    void leavesNativePassthroughContentsOutOfResolution(String shown, @TempDir Path root) {
        assertEquals(List.of(), read(root, "Text " + shown + ".\n").markup().anchors());
    }

    @Test
    void preservesLiveBacktickAnchorsForTheirExistingRule(@TempDir Path root) {
        assertEquals(
            List.of("shown"), read(root, "Text `[[shown,Shown]]`.\n")
                .markup().anchors().stream().map(Anchor::id).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "____", "--", "|==="})
    void rejectsSourceOwnershipInsideContainersBeforeAndAfterActualSources(String delimiter, @TempDir Path root) {
        Document document = containerSources(root, delimiter, ". [[shown,Shown]]_Shown_\n");
        assertEquals(
            List.of("record"), document.markup().bibliography().stream().map(entry -> entry.anchor().id()).toList()
        );
        assertTrue(document.markup().anchors().stream().anyMatch(anchor -> "shown".equals(anchor.id())));
        assertEquals(
            !"____".equals(delimiter), new AuthorWording(document.source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("shown.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "____", "--", "|==="})
    void keepsMalformedContainerItemsOutOfCandidateDiagnosticsAndMasking(String delimiter, @TempDir Path root) {
        Document document = containerSources(root, delimiter, ". [[shown,]]_Shown_\n");
        assertEquals(
            List.of("record"), new BibliographyItems(document.source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertEquals(
            !"____".equals(delimiter), new AuthorWording(document.source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("shown.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    @Test
    void keepsAnExplicitParagraphQuotationOutOfSourceCandidates(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("quoted.adoc", "[quote]\n. [[quoted,]]_Quoted_\n" + FIELDS + "\n");
        Document document = read(
            root, SECTION + ". [[record,Record]]_Record_\n" + FIELDS
                + "\ninclude::quoted.adoc[]\n"
        );
        assertEquals(
            List.of("record"), new BibliographyItems(document.source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertFalse(
            new AuthorWording(document.source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("quoted.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    private static Document containerSources(Path root, String delimiter, String item) {
        Fixtures fixtures = new Fixtures(root);
        String opening = "|===".equals(delimiter) ? "[cols=\"a\"]\n|===\na|\n" : delimiter + "\n";
        String nested = opening + SECTION + item + FIELDS + delimiter + "\n";
        fixtures.written("shown.adoc", nested);
        return read(
            root, "include::shown.adoc[]\n\n" + SECTION
                + ". [[record,Record]]_Record_\n" + FIELDS + "\ninclude::shown.adoc[]\n"
        );
    }

    private static Document read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }
}
