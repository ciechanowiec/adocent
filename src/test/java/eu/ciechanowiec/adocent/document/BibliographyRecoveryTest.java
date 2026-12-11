package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.Bibliography;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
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
        ParsedDocument before = included(fixtures);
        assertEquals(List.of("sources", RECORD), anchors(before));
        fixtures.written("records.adoc", control.replace("[[sources]]", marker));
        ParsedDocument changed = included(fixtures);
        assertEquals(
            "Record", changed.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE)
        );
        assertEquals(before.document().markup().bibliography(), changed.document().markup().bibliography());
        assertEquals("[[Sources]]".equals(marker) ? List.of("Sources", RECORD) : List.of(RECORD), anchors(changed));
        assertEquals(
            Fixtures.span("records.adoc 4:3-4:19"), changed.document().markup().bibliography().getFirst().anchor()
                .span()
        );
        assertEquals(
            6, new BibliographyItems(changed.document().source()).all().getFirst().block().fields().getFirst().line()
                .number()
        );
        assertTrue(new SourcesSection(changed.document().source()).anchor().isEmpty());
        AuthorWording wording = new AuthorWording(changed.document().source());
        assertFalse(wording.text().contains("Title::"));
        assertEquals("Root prose.", wording.masked().at(5).text());
        fixtures.written("records.adoc", control);
        assertEquals(before.document().markup().bibliography(), included(fixtures).document().markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]]", ""})
    void retainsHeadlessRecordsWithoutAdoptingThePrecedingTopic(String marker, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("records.adoc", marker + "\n\n\n" + ENTRY);
        ParsedDocument document = included(fixtures);
        assertEquals(
            List.of(RECORD), new BibliographyItems(document.document().source()).all().stream()
                .map(item -> item.declaration().identifier()).toList()
        );
        assertTrue(new SourcesSection(document.document().source()).heading().isEmpty());
        assertEquals(
            "Record", document.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE)
        );
        assertEquals(
            Fixtures.span("records.adoc 4:1-4:27"), document.document().markup().bibliography().getFirst().span()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[record,]]", "[[record name,Record]]", "[[record,Record]"})
    void recoversMalformedCandidatesWithoutResolvingTheirAnchors(String declaration, @TempDir Path root) {
        ParsedDocument document = read(root, "== Sources\n\n" + ENTRY.replace("[[record,Record]]", declaration));
        assertEquals(1, new BibliographyItems(document.document().source()).all().size());
        assertEquals(List.of(), document.document().markup().bibliography());
        assertEquals(List.of(), anchors(document));
        assertFalse(new AuthorWording(document.document().source()).text().contains("Title::"));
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
        ParsedDocument document = read(root, displayed + SECTION + ENTRY + "\n" + displayed);
        assertEquals(1, document.document().markup().bibliography().size());
        assertEquals(1, new BibliographyItems(document.document().source()).all().size());
        assertTrue(
            new Bibliography(document.document().source()).lines().stream()
                .noneMatch(position -> document.document().source().at(position).path().equals(Path.of("shown.adoc")))
        );
        assertEquals(List.of(), read(root, displayed).document().markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Author supplied prose.", "Text.footnote:note[Ordinary detail.]", "== Sources\n\nExplanatory prose.",
            ". [[term]]A definition.\nKey:: Value\n",
            "[quote]\n. [[term]]A definition.\n[horizontal.source-fields]\nTitle:: Value\n"}
    )
    void leavesUncorroboratedProseOutsideTheBibliography(String text, @TempDir Path root) {
        ParsedDocument document = read(root, text);
        assertEquals(List.of(), new BibliographyItems(document.document().source()).all());
        assertEquals(List.of(), document.document().markup().bibliography());
        assertTrue(new SourcesSection(document.document().source()).unmarked().isEmpty());
        assertEquals(List.of(), new Bibliography(document.document().source()).lines().stream().toList());
    }

    @Test
    void limitsRecoveryToExplicitRecordsBeforeTheNextHeading(@TempDir Path root) {
        ParsedDocument document = read(
            root, "== Sources\n\n" + ENTRY + "\n. [[definition]]Definition.\nKey:: Value\n"
                + "\n== Later\n\n" + ENTRY.replace(RECORD, "later")
        );
        assertEquals(
            List.of(RECORD, "later"), document.document().markup().bibliography().stream().map(
                entry -> entry.anchor().id()
            ).toList()
        );
        String wording = new AuthorWording(document.document().source()).text();
        assertTrue(wording.contains("Key:: Value"), wording);
        assertTrue(wording.contains("Title:: Record"), wording);
        assertEquals(
            List.of("== Later"), new SourcesSection(document.document().source()).following().stream()
                .filter(line -> SourcesSection.title(line).isPresent()).map(SourceLine::text).toList()
        );
    }

    @Test
    void keepsSourceOnlyPrecedenceWhileNativeRecordsRemainRecognized(@TempDir Path root) {
        ParsedDocument document = read(root, ENTRY.replace(RECORD, "earlier") + "\n" + SECTION + ENTRY);
        assertEquals(
            List.of("earlier", RECORD), document.document().markup().bibliography().stream().map(
                entry -> entry.anchor().id()
            ).toList()
        );
        assertTrue(new AuthorWording(document.document().source()).text().contains("Title:: Record"));
    }

    private static ParsedDocument included(Fixtures fixtures) {
        return fixtures.parsed(
            "document.adoc", "= Notes\n\n== Topic\n\nRoot prose.\n\ninclude::records.adoc[]\n",
            Language.ENGLISH
        );
    }

    private static ParsedDocument read(Path root, String text) {
        return new Fixtures(root).parsed("document.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }

    private static List<String> anchors(ParsedDocument document) {
        return document.document().markup().anchors().stream().map(Anchor::id).toList();
    }
}
