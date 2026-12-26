package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceFieldValue;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Explicit native source roles establish records independently of declarations and field validity.
 */
class ExplicitSourceRecordsTest {

    private static final String ITEM = ". [[record,Record]]_Record_\n";

    private static final String FIELDS = """
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email
        """;

    private static final String SECTION = "[[sources]]\n== Sources\n\n";

    @ParameterizedTest
    @ValueSource(strings = {"[horizontal,role=source-fields]", "[.source-fields]"})
    void discoversVariantRolesWithoutTitleOrSectionRequirements(String role, @TempDir Path root) {
        ParsedDocument document = read(
            root, ITEM + FIELDS.replace("[horizontal.source-fields]", role)
                .replace("Title:: Record\n", "")
        );
        assertEquals(1, document.facts().sourceRecords().size());
        assertEquals(List.of("Request of", "By"), fields(document));
        assertEquals("email", document.document().markup().bibliography().getFirst().fields().get(AccessField.BY));
        assertFalse(new AuthorWording(document).text().contains("Request of::"));
        assertEquals(
            "[horizontal,role=source-fields]".equals(role),
            document.facts().sourceRecords().getFirst().fields().orElseThrow().styled()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {". _Record_\n", "", ". [[record,Record\n]]_Record_\n"})
    void retainsUndeclaredRecordsWithoutInventingResolvingEntries(String header, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + header + FIELDS);
        assertEquals(List.of("Title", "Request of", "By"), fields(document));
        assertEquals(List.of(), document.document().markup().bibliography());
        assertFalse(document.document().markup().anchors().stream().anyMatch(anchor -> "record".equals(anchor.id())));
        assertFalse(new AuthorWording(document).text().contains("Title::"));
        assertEquals(1, read(root, SECTION + ITEM + FIELDS).document().markup().bibliography().size());
    }

    @Test
    void preservesDetachedRecordFieldsWithoutGivingThemToThePrecedingEntry(@TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + "\n" + FIELDS);
        List<SourceRecord> records = document.facts().sourceRecords();
        assertEquals(2, records.size());
        assertTrue(records.getFirst().fields().isEmpty());
        assertEquals(9, records.getLast().position());
        assertEquals("Record", records.getLast().fields().orElseThrow().values().getFirst().value());
        assertEquals(0, document.document().markup().bibliography().getFirst().fields().size());
        assertFalse(new AuthorWording(document).text().contains("Title::"));
    }

    @Test
    void discoversWrappedItemTextWithACompleteDeclaration(@TempDir Path root) {
        ParsedDocument document = read(root, ITEM.replace("_Record_", "_Record_\ncontinued label") + FIELDS);
        assertEquals(List.of("Title", "Request of", "By"), fields(document));
        assertEquals("record", document.document().markup().bibliography().getFirst().anchor().id());
        assertFalse(new AuthorWording(document).text().contains("Title::"));
    }

    @Test
    void keepsCanonicalIdentityWhenAnExplicitRecordPrecedesIt(@TempDir Path root) {
        ParsedDocument document = read(
            root, ITEM + FIELDS + "\n" + SECTION
                + ITEM.replace("record,Record", "copy,Copy") + FIELDS
        );
        SourcesSection section = new SourcesSection(document);
        assertEquals(9, section.anchor().orElseThrow().number());
        assertEquals(10, section.heading().orElseThrow().number());
        assertEquals(List.of(3), section.misplaced());
        assertEquals(2, document.document().markup().bibliography().size());
        assertFalse(new AuthorWording(document).text().contains("Title::"));
    }

    @Test
    void distinguishesRepeatedOrphanIncludesAndKeepsTheirActualBlankFields(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("fields.adoc", FIELDS.replace("By:: email", "By::"));
        ParsedDocument document = read(root, SECTION + "include::fields.adoc[]\n\n//\n\ninclude::fields.adoc[]\n");
        List<SourceRecord> records = document.facts().sourceRecords();
        assertEquals(2, records.size());
        assertTrue(records.getFirst().position() < records.getLast().position());
        assertEquals(
            document.document().source().at(records.getFirst().position()),
            document.document().source().at(records.getLast().position())
        );
        assertEquals("", records.getFirst().fields().orElseThrow().values().getLast().value());
        assertEquals("", records.getLast().fields().orElseThrow().values().getLast().value());
        assertEquals(List.of(), document.document().markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "====", "____", "--", "|==="})
    void doesNotPromoteDisplayedExplicitOrphans(String delimiter, @TempDir Path root) {
        String opening = "|===".equals(delimiter) ? "[cols=\"a\"]\n|===\na|\n" : delimiter + "\n";
        ParsedDocument document = read(root, opening + FIELDS + delimiter + "\n");
        assertEquals(List.of(), document.facts().sourceRecords());
        assertEquals(List.of(), document.document().markup().bibliography());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Ordinary prose.\n", "== Sources\n\nTitle:: Record\n", ". [[term]]A definition.\nKey:: Value\n"}
    )
    void leavesUnmarkedDefinitionsAndNoSourceDocumentsUnpromoted(String text, @TempDir Path root) {
        ParsedDocument document = read(root, text);
        assertEquals(List.of(), document.facts().sourceRecords());
        assertEquals(List.of(), document.document().markup().bibliography());
    }

    @Test
    void keepsLaterOrdinaryDefinitionsVisibleBesideAnExplicitSourceRecord(@TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS + "\n== Later\n\n"
                + ". [[term,Term]]A definition.\nKey:: Value\n\n"
                + ITEM.replace("record,Record", "later,Later") + FIELDS
        );
        assertEquals(
            List.of("record", "later"), document.document().markup().bibliography().stream()
                .map(entry -> entry.anchor().id()).toList()
        );
        assertTrue(new AuthorWording(document).text().contains("Key:: Value"));
        assertTrue(new AuthorWording(document).text().contains("A definition."));
        assertFalse(new AuthorWording(document).text().contains("Title:: Record"));
        assertEquals(1, new SourcesSection(document).misplaced().size());
    }

    @Test
    void retainsAnExplicitOuterUnorderedOwnerWithoutProjectingAnEntry(@TempDir Path root) {
        String ordered = ITEM + FIELDS + "\n" + SECTION;
        String unordered = ordered.replace(". [[", "* [[");
        ParsedDocument document = read(root, unordered);
        assertEquals(List.of("Title", "Request of", "By"), fields(document));
        SourceRecord sourceRecord = document.facts().sourceRecords().getFirst();
        assertEquals(3, sourceRecord.position());
        assertEquals(5, sourceRecord.fields().orElseThrow().position().orElseThrow());
        assertEquals(List.of(), document.document().markup().bibliography());
        assertFalse(new AuthorWording(document).text().contains("Title::"));
        ParsedDocument ordinary = read(root, unordered.replace("[horizontal.source-fields]", "[horizontal]"));
        assertEquals(List.of(), ordinary.facts().sourceRecords());
        assertEquals(List.of(), ordinary.document().markup().bibliography());
        assertTrue(new AuthorWording(ordinary).text().contains("Title::"));
        ParsedDocument restored = read(root, ordered);
        assertEquals("record", restored.document().markup().bibliography().getFirst().anchor().id());
        assertEquals(
            "Record", restored.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE)
        );
    }

    private static List<String> fields(ParsedDocument document) {
        return document.facts().sourceRecords().getFirst().fields().orElseThrow().values().stream()
            .map(SourceFieldValue::key).toList();
    }

    private static ParsedDocument read(Path root, String text) {
        return new Fixtures(root).parsed("notes.adoc", "= Notes\n\n" + text, Language.ENGLISH);
    }
}
