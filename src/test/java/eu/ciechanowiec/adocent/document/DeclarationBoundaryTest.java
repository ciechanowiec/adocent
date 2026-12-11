package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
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
 * Native declarations, source candidates and displayed source records have separate identities.
 */
class DeclarationBoundaryTest {

    private static final char NARROW_NO_BREAK = 0x202F;
    private static final char NO_BREAK = 0xA0;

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
        ParsedDocument document = read(
            root, SECTION + ". [[" + identifier + ",Record]]_Record_\n" + FIELDS
                + "\nxref:#" + identifier + "[Record]\n"
        );
        assertEquals(
            List.of("sources", identifier), document.document().markup().anchors().stream().map(Anchor::id).toList()
        );
        assertEquals(
            List.of(identifier), document.document().markup().bibliography().stream().map(entry -> entry.anchor().id())
                .toList()
        );
        assertEquals(
            List.of(true), document.document().markup().references().stream().map(Reference::resolved).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Record, annual", "Record [Draft] edition"})
    void keepsCommasAndSingleClosingBracketsInReferenceLabels(String label, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ". [[record," + label + "]]_" + label + "_\n" + FIELDS);
        assertEquals(
            List.of(label), document.document().markup().bibliography().stream().map(BibliographyEntry::label).toList()
        );
        assertEquals(label, document.document().markup().anchors().getLast().referenceText().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[[record,]]", "[[2026-record,Record]]", "[[,Record]]", "[[record name,Record]]", "[[record,Record]"}
    )
    void keepsMalformedSourceMetadataMaskedWithoutInventingAnAnchor(String declaration, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ". " + declaration + "_Record_\n" + FIELDS);
        assertEquals(List.of("sources"), document.document().markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(List.of(), document.document().markup().bibliography());
        String wording = new AuthorWording(document.document().source()).text();
        assertFalse(wording.contains("Title::"), wording);
        assertFalse(wording.contains("By::"), wording);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[[record]]", "[[record, ]]", "[[record," + NO_BREAK + "]]", "[[record," + NARROW_NO_BREAK + "]]"}
    )
    void keepsRealDeclarationsWithMissingOrBlankLabelsInTheSchemaPath(String declaration, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ". " + declaration + "_Record_\n" + FIELDS);
        assertEquals(
            List.of("sources", "record"), document.document().markup().anchors().stream().map(Anchor::id).toList()
        );
        assertEquals(1, document.document().markup().bibliography().size());
        assertEquals("", document.document().markup().bibliography().getFirst().label());
    }

    @Test
    void doesNotEquateDifferentUnicodeNormalizations(@TempDir Path root) {
        ParsedDocument document = read(root, "[[żółć]]Text.\n\nxref:#żółć[Text]\n");
        assertEquals(List.of("żółć"), document.document().markup().anchors().stream().map(Anchor::id).toList());
        assertEquals(
            List.of(false), document.document().markup().references().stream().map(Reference::resolved).toList()
        );
    }

    @Test
    void bindsEachEntryToItsOwnDeclarationOccurrence(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("second.adoc", ". [[record,Second]]_Second_\n" + FIELDS);
        ParsedDocument document = read(
            root, SECTION + ". [[record,First]]_First_\n" + FIELDS
                + "\ninclude::second.adoc[]\n"
        );
        List<BibliographyEntry> entries = document.document().markup().bibliography();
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
        assertEquals(List.of(), read(root, shown + "\n").document().markup().anchors());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "++[[shown,Shown]]++", "word++[[shown,Shown]]++word", "word+++[[shown,Shown]]+++word",
            "pass:[[[shown]]]", "$$[[shown,Shown]]$$", "\\++[[shown,Shown]]++"
        }
    )
    void leavesNativePassthroughContentsOutOfResolution(String shown, @TempDir Path root) {
        assertEquals(List.of(), read(root, "Text " + shown + ".\n").document().markup().anchors());
    }

    @Test
    void preservesLiveBacktickAnchorsForTheirExistingRule(@TempDir Path root) {
        assertEquals(
            List.of("shown"), read(root, "Text `[[shown,Shown]]`.\n")
                .document().markup().anchors().stream().map(Anchor::id).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "____", "--", "|==="})
    void rejectsSourceOwnershipInsideContainersBeforeAndAfterActualSources(String delimiter, @TempDir Path root) {
        ParsedDocument document = containerSources(root, delimiter, ". [[shown,Shown]]_Shown_\n");
        assertEquals(
            List.of("record"), document.document().markup().bibliography().stream().map(entry -> entry.anchor().id())
                .toList()
        );
        assertTrue(document.document().markup().anchors().stream().anyMatch(anchor -> "shown".equals(anchor.id())));
        assertEquals(
            !"____".equals(delimiter), new AuthorWording(document.document().source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("shown.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "____", "--", "|==="})
    void keepsMalformedContainerItemsOutOfCandidateDiagnosticsAndMasking(String delimiter, @TempDir Path root) {
        ParsedDocument document = containerSources(root, delimiter, ". [[shown,]]_Shown_\n");
        assertEquals(
            List.of("record"), new BibliographyItems(document.document().source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertEquals(
            !"____".equals(delimiter), new AuthorWording(document.document().source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("shown.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    @Test
    void keepsAnExplicitParagraphQuotationOutOfSourceCandidates(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("quoted.adoc", "[quote]\n. [[quoted,]]_Quoted_\n" + FIELDS + "\n");
        ParsedDocument document = read(
            root, SECTION + ". [[record,Record]]_Record_\n" + FIELDS
                + "\ninclude::quoted.adoc[]\n"
        );
        assertEquals(
            List.of("record"), new BibliographyItems(document.document().source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertFalse(
            new AuthorWording(document.document().source()).masked().lines().stream()
                .filter(line -> line.path().equals(Path.of("quoted.adoc"))).anyMatch(
                    line -> line.text().contains("Title::")
                )
        );
    }

    private static ParsedDocument containerSources(Path root, String delimiter, String item) {
        Fixtures fixtures = new Fixtures(root);
        String opening = "|===".equals(delimiter) ? "[cols=\"a\"]\n|===\na|\n" : delimiter + "\n";
        String nested = opening + SECTION + item + FIELDS + delimiter + "\n";
        fixtures.written("shown.adoc", nested);
        return read(
            root, "include::shown.adoc[]\n\n" + SECTION
                + ". [[record,Record]]_Record_\n" + FIELDS + "\ninclude::shown.adoc[]\n"
        );
    }

    private static ParsedDocument read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }
}
