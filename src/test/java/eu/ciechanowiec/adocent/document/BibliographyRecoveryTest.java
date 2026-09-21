package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Explicit source records survive damaged section markup without capturing ordinary document text.
 */
class BibliographyRecoveryTest {

    private static final String RECORD = "record";

    private static final String SECTION = "[[sources]]\n== Sources\n\n";

    private static final String ENTRY = """
        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email
        """;

    @ParameterizedTest
    @ValueSource(strings = {"", "[[Sources]]", "[[sources,]]", "[[sources]"})
    void recoversIncludedRecordsWithoutManufacturingTheSectionAnchor(String marker, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        String control = SECTION + ENTRY;
        fixtures.written("records.adoc", control);
        Document before = included(fixtures);
        assertEquals(List.of("sources", RECORD), anchors(before));
        fixtures.written("records.adoc", control.replace("[[sources]]", marker));
        Document changed = included(fixtures);
        assertEquals("Record", changed.markup().bibliography().getFirst().fields().get("Title"));
        assertEquals(before.markup().bibliography(), changed.markup().bibliography());
        assertEquals("[[Sources]]".equals(marker) ? List.of("Sources", RECORD) : List.of(RECORD), anchors(changed));
        assertEquals(
            Fixtures.span("records.adoc 4:3-4:19"), changed.markup().bibliography().getFirst().anchor().span()
        );
        assertEquals(
            6, new BibliographyItems(changed.source()).all().getFirst().block().fields().getFirst().line().number()
        );
        assertTrue(new SourcesSection(changed.source()).anchor().isEmpty());
        assertFalse(new AuthorWording(changed.source()).text().contains("Title::"));
        assertEquals("Root prose.", new AuthorWording(changed.source()).masked().at(5).text());
        fixtures.written("records.adoc", control);
        assertEquals(before.markup().bibliography(), included(fixtures).markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]]", ""})
    void retainsHeadlessRecordsWithoutAdoptingThePrecedingTopic(String marker, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("records.adoc", marker + "\n\n\n" + ENTRY);
        Document document = included(fixtures);
        assertEquals(
            List.of(RECORD), new BibliographyItems(document.source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertTrue(new SourcesSection(document.source()).heading().isEmpty());
        assertEquals("Record", document.markup().bibliography().getFirst().fields().get("Title"));
        assertEquals(Fixtures.span("records.adoc 4:1-4:27"), document.markup().bibliography().getFirst().span());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[record,]]", "[[record name,Record]]", "[[record,Record]"})
    void recoversMalformedCandidatesWithoutResolvingTheirAnchors(String declaration, @TempDir Path root) {
        Document document = read(root, "== Sources\n\n" + ENTRY.replace("[[record,Record]]", declaration));
        assertEquals(1, new BibliographyItems(document.source()).all().size());
        assertEquals(List.of(), document.markup().bibliography());
        assertEquals(List.of(), anchors(document));
        assertFalse(new AuthorWording(document.source()).text().contains("Title::"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "....", "////", "++++", "====", "____", "--", "|==="})
    void excludesRecoveryInsideContainersSplitAcrossIncludes(String delimiter, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        String opening = "|===".equals(delimiter) ? "[cols=\"a\"]\n|===\na|\n" : delimiter + "\n";
        fixtures.written("opening.adoc", opening);
        fixtures.written("shown.adoc", "[[Sources]]\n== Sources\n\n" + ENTRY);
        fixtures.written("closing.adoc", delimiter + "\n");
        String displayed = "include::opening.adoc[]\ninclude::shown.adoc[]\ninclude::closing.adoc[]\n\n";
        Document document = read(root, displayed + SECTION + ENTRY + "\n" + displayed);
        assertEquals(1, document.markup().bibliography().size());
        assertEquals(1, new BibliographyItems(document.source()).all().size());
        assertTrue(
            new Bibliography(document.source()).lines().stream()
                .noneMatch(position -> document.source().at(position).path().equals(Path.of("shown.adoc")))
        );
        assertEquals(List.of(), read(root, displayed).markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Author supplied prose.", "Text.footnote:note[Ordinary detail.]", "== Sources\n\nExplanatory prose.",
            ". [[term]]A definition.\nKey:: Value\n",
            ". [[term]]A definition.\n[horizontal.source-fields]\nKey:: Value\n",
            "[quote]\n. [[term]]A definition.\n[horizontal.source-fields]\nTitle:: Value\n"}
    )
    void leavesUncorroboratedProseOutsideTheBibliography(String text, @TempDir Path root) {
        Document document = read(root, text);
        assertEquals(List.of(), new BibliographyItems(document.source()).all());
        assertEquals(List.of(), document.markup().bibliography());
        assertTrue(new SourcesSection(document.source()).unmarked().isEmpty());
        assertEquals(List.of(), new Bibliography(document.source()).lines().stream().toList());
    }

    @Test
    void limitsRecoveryToExplicitRecordsBeforeTheNextHeading(@TempDir Path root) {
        Document document = read(
            root, "== Sources\n\n" + ENTRY + "\n. [[definition]]Definition.\nKey:: Value\n"
                + "\n== Later\n\n" + ENTRY.replace(RECORD, "later")
        );
        assertEquals(
            List.of(RECORD), document.markup().bibliography().stream().map(entry -> entry.anchor().id()).toList()
        );
        String wording = new AuthorWording(document.source()).text();
        assertTrue(wording.contains("Key:: Value"), wording);
        assertTrue(wording.contains("Title:: Record"), wording);
        assertEquals(
            List.of("== Later"), new SourcesSection(document.source()).following().stream()
                .filter(line -> SourcesSection.title(line).isPresent()).map(SourceLine::text).toList()
        );
    }

    @Test
    void keepsCanonicalSectionPrecedenceWithoutMaskingEarlierRecords(@TempDir Path root) {
        Document document = read(root, ENTRY.replace(RECORD, "earlier") + "\n" + SECTION + ENTRY);
        assertEquals(
            List.of(RECORD), document.markup().bibliography().stream().map(entry -> entry.anchor().id()).toList()
        );
        assertTrue(new AuthorWording(document.source()).text().contains("Title:: Record"));
    }

    private static Document included(Fixtures fixtures) {
        return fixtures.parsed(
            "document.adoc", "= Notes\n\n== Topic\n\nRoot prose.\n\ninclude::records.adoc[]\n",
            Language.ENGLISH
        );
    }

    private static Document read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }

    private static List<String> anchors(Document document) {
        return document.markup().anchors().stream().map(Anchor::id).toList();
    }
}
