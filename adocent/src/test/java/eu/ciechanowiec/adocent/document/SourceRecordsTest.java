package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.tree.SourceRecords;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceFieldValue;
import eu.ciechanowiec.adocent.facts.parse.SourceFields;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.StructuralNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native parentage and term occurrences bind source metadata independently of source proximity.
 */
class SourceRecordsTest {

    private static final String TITLE_KEY = "Title";

    private static final String REQUEST_KEY = "Request of";

    private static final String TITLE = "Title:: Record";

    private static final String BY = "By";

    private static final int EXPANDED_TITLE = 12;

    private static final int EXPANDED_REQUEST = 13;

    private static final int EXPANDED_BY = 14;

    private static final String SECTION = "[[sources]]\n== Sources\n\n";

    private static final String ITEM = ". [[record,Record]]_Record_\n";

    private static final String FIELDS = """
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email
        """;

    @Test
    void mapsACommentInterruptedValueOnlyToItsActualLines(@TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS.replace(
                TITLE,
                "Title:: A long\n// Comment\nrecord title"
            )
        );
        SourceFieldValue title = sourceRecord(document).fields().orElseThrow().values().getFirst();
        assertEquals("A long\nrecord title", title.value());
        assertEquals(List.of(8, 10), title.positions());
        assertFalse(title.singleLine().orElseThrow());
        assertFalse(new AuthorWording(document).text().contains("record title"));
        assertEquals("record title", document.document().source().at(10).text());
    }

    @Test
    void mapsAnActiveDirectiveInTheFinalValueWithoutGuessingPositions(@TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS.replace(
                "By:: email", "By:: A long\nifdef::backend-html5[]\nrecord title\nendif::[]"
            )
        );
        SourceFieldValue value = sourceRecord(document).fields().orElseThrow().values().getLast();
        assertEquals("A long\nrecord title", value.value());
        assertEquals(List.of(), value.positions());
        assertFalse(value.singleLine().orElseThrow());
        assertTrue(new AuthorWording(document).text().contains("record title"));
    }

    @Test
    void retainsNativeFieldsWhenPreprocessingDisplacesTheirCursors(@TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS.replace(
                TITLE, "Title:: A long\nifdef::backend-html5[]\nrecord title\nendif::[]"
            )
        );
        SourceFields fields = sourceRecord(document).fields().orElseThrow();
        assertEquals(List.of(TITLE_KEY, REQUEST_KEY, BY), fields.values().stream().map(SourceFieldValue::key).toList());
        assertEquals("A long\nrecord title", fields.values().getFirst().value());
        assertTrue(fields.values().stream().allMatch(value -> value.positions().isEmpty()));
        assertFalse(fields.values().getFirst().singleLine().orElseThrow());
        assertTrue(fields.values().stream().skip(1).allMatch(value -> value.singleLine().isEmpty()));
        assertEquals(
            List.of(6), new BibliographyItems(document).all().getFirst().block().divided().stream()
                .map(SourceLine::number).toList()
        );
        assertEquals(
            "email", document.document().markup().bibliography().getFirst().fields().get(
                AccessField.BY
            )
        );
        assertTrue(new AuthorWording(document).text().contains("record title"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"backend-html5", "unavailable"})
    void preservesConditionalNativeFieldsWithoutGuessingTheirPositions(String attribute, @TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS.replace(
                "Request of::",
                "ifdef::" + attribute + "[]\nStatus:: unknown\nendif::[]\nRequest of::"
            )
        );
        SourceFields fields = sourceRecord(document).fields().orElseThrow();
        Map<SourceFieldName, String> values = document.document().markup().bibliography().getFirst().fields();
        assertEquals("Record", values.get(CommonField.TITLE));
        assertEquals("21 September 2026", values.get(AccessField.REQUEST_OF));
        assertEquals("email", values.get(AccessField.BY));
        assertEquals("backend-html5".equals(attribute), values.containsKey(CommonField.STATUS));
        assertTrue(fields.values().stream().allMatch(value -> value.positions().isEmpty()));
        assertTrue(fields.values().stream().allMatch(value -> value.singleLine().isEmpty()));
        assertEquals(List.of(), new BibliographyItems(document).all().getFirst().block().divided());
        assertEquals(
            List.of(6), new BibliographyItems(document).all().getFirst().block().fields().stream()
                .map(field -> field.line().number()).distinct().toList()
        );
        String wording = new AuthorWording(document).text();
        assertFalse(wording.contains(TITLE));
        assertFalse(wording.contains("Request of::"));
        assertFalse(wording.contains("By::"));
        assertFalse(wording.contains("Status::"));
    }

    @Test
    void neverSearchesPastUnrelatedContentForAValueMatch(@TempDir Path root) {
        ParsedDocument document = read(
            root, SECTION + ITEM + FIELDS.replace(
                "By:: email",
                "By:: A long\nifdef::unavailable[]\nUnrelated content.\nendif::[]\nrecord title"
            )
        );
        SourceFieldValue title = sourceRecord(document).fields().orElseThrow().values().getLast();
        assertEquals("A long\nrecord title", title.value());
        assertEquals(List.of(), title.positions());
        assertFalse(title.singleLine().orElseThrow());
        assertTrue(new AuthorWording(document).text().contains("Unrelated content."));
        assertTrue(new AuthorWording(document).text().contains("record title"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "____", "--", "|==="})
    void keepsContainerRecordsOutOfDocumentAwareOwnershipAndMasking(String delimiter, @TempDir Path root) {
        String opening = "|===".equals(delimiter) ? "[cols=\"a\"]\n|===\na|\n" : delimiter + "\n";
        ParsedDocument document = read(root, opening + SECTION + ITEM + FIELDS + delimiter + "\n");
        assertEquals(List.of(), document.facts().sourceRecords());
        assertEquals(List.of(), document.document().markup().bibliography());
        assertEquals(!"____".equals(delimiter), new AuthorWording(document).text().contains(TITLE));
    }

    @Test
    void separatesSourceOnlyAndParsedMasksForTheSameWrittenLines(@TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + FIELDS.replace(TITLE, "Title:: Record\ncontinued"));
        DocumentSource source = document.document().source();
        assertTrue(new AuthorWording(source).text().contains("continued"));
        assertFalse(new AuthorWording(document).text().contains("continued"));
        assertTrue(new AuthorWording(source).text().contains("continued"));
        assertFalse(new AuthorWording(document).text().contains("continued"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]]", "", "[[Sources]]", "[[sources]"})
    void bindsIncludedAndRecoveredRecordsToTheirOwnNativeFields(String marker, @TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("records.adoc", SECTION.replace("[[sources]]", marker) + ITEM + FIELDS);
        ParsedDocument document = fixtures.parsed(
            "notes.adoc",
            "= Notes\n\n== Topic\n\nRoot prose.\n\ninclude::records.adoc[]\n", Language.ENGLISH
        );
        SourceRecord sourceRecord = document.facts().sourceRecords().getFirst();
        SourceFields fields = sourceRecord.fields().orElseThrow();
        assertEquals(10, sourceRecord.position());
        assertEquals(EXPANDED_TITLE, fields.position().orElseThrow());
        assertTrue(fields.styled());
        assertEquals(
            List.of(TITLE_KEY, REQUEST_KEY, BY), fields.values().stream().map(SourceFieldValue::key).toList()
        );
        assertEquals(
            List.of(List.of(EXPANDED_TITLE), List.of(EXPANDED_REQUEST), List.of(EXPANDED_BY)), fields.values().stream()
                .map(SourceFieldValue::positions).toList()
        );
        assertEquals(
            List.of(6, 7, 8), new BibliographyItems(document).all().getFirst().block().fields().stream()
                .map(field -> field.line().number()).toList()
        );
        assertEquals(
            "email", document.document().markup().bibliography().getFirst().fields().get(
                AccessField.BY
            )
        );
        assertEquals("Root prose.", new AuthorWording(document).masked().at(5).text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n//\n\n", "* Nested item\n"})
    void refusesDetachedOrNestedFieldOwnership(String separator, @TempDir Path root) {
        ParsedDocument control = read(root, SECTION + ITEM + FIELDS);
        assertTrue(sourceRecord(control).fields().isPresent());
        ParsedDocument changed = read(root, SECTION + ITEM + separator + FIELDS);
        assertTrue(sourceRecord(changed).fields().isEmpty());
        assertEquals(Map.of(), changed.document().markup().bibliography().getFirst().fields());
        assertEquals(separator.startsWith("*"), new AuthorWording(changed).text().contains(TITLE));
        assertEquals(
            control.document().markup().bibliography(), read(root, SECTION + ITEM + FIELDS).document().markup()
                .bibliography()
        );
    }

    @Test
    void assignsASiblingsRecordOnlyToThatSibling(@TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + ITEM.replace("record,Record", "copy,Copy") + FIELDS);
        assertEquals(Map.of(), document.document().markup().bibliography().getFirst().fields());
        assertEquals(
            "Record", document.document().markup().bibliography().getLast().fields().get(
                CommonField.TITLE
            )
        );
        assertTrue(document.facts().sourceRecords().getFirst().fields().isEmpty());
        assertTrue(document.facts().sourceRecords().getLast().fields().isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Title::\nRecord", "Title:: A long\nrecord title", "Title::\n+\n----\nRecord\n----"})
    void retainsActualValuesWhileRejectingTheirPhysicalLayout(String title, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + FIELDS.replace(TITLE, title));
        SourceFields fields = sourceRecord(document).fields().orElseThrow();
        SourceFieldValue value = fields.values().getFirst();
        assertFalse(value.singleLine().orElseThrow());
        assertEquals(8, value.positions().getFirst());
        assertEquals(
            List.of(TITLE_KEY, REQUEST_KEY, BY), fields.values().stream().map(SourceFieldValue::key).toList()
        );
        assertFalse(new AuthorWording(document).text().contains("record title"));
        ParsedDocument conditional = read(
            root, SECTION + ITEM + FIELDS.replace(TITLE, title).replace(
                "Request of::",
                "ifdef::backend-html5[]\nStatus:: unknown\nendif::[]\nRequest of::"
            )
        );
        SourceFieldValue unlocated = sourceRecord(conditional).fields().orElseThrow().values().getFirst();
        assertTrue(unlocated.positions().isEmpty());
        assertFalse(unlocated.singleLine().orElseThrow());
    }

    @Test
    void preservesPresentBlankTermsAndDoesNotAssignSharedValuesBackwards(@TempDir Path root) {
        ParsedDocument blank = read(root, SECTION + ITEM + FIELDS.replace("By:: email", "By::"));
        SourceFieldValue last = sourceRecord(blank).fields().orElseThrow().values().getLast();
        assertEquals(BY, last.key());
        assertEquals("", last.value());
        assertTrue(last.singleLine().orElseThrow());
        assertTrue(
            blank.document().markup().bibliography().getFirst().fields().containsKey(
                AccessField.BY
            )
        );
        ParsedDocument shared = read(root, SECTION + ITEM + FIELDS.replace(TITLE, "Title::\nType:: Report"));
        List<SourceFieldValue> values = sourceRecord(shared).fields().orElseThrow().values();
        assertEquals("", values.getFirst().value());
        assertEquals("Report", values.get(1).value());
        assertFalse(values.getFirst().singleLine().orElseThrow());
        assertFalse(values.get(1).singleLine().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(strings = {"A Guide to Type:: Markers", "A Guide to `By::` Markers"})
    void doesNotSplitLiteralFieldWordsInsideOneValue(String title, @TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + FIELDS.replace(TITLE, "Title:: " + title));
        List<SourceFieldValue> values = sourceRecord(document).fields().orElseThrow().values();
        assertEquals(List.of(TITLE_KEY, REQUEST_KEY, BY), values.stream().map(SourceFieldValue::key).toList());
        assertEquals(title, values.getFirst().value());
        assertTrue(values.getFirst().singleLine().orElseThrow());
    }

    @Test
    void doesNotManufactureAMergedRequiredField(@TempDir Path root) {
        ParsedDocument document = read(root, SECTION + ITEM + FIELDS.replace("\nBy:: email", " By:: email"));
        assertEquals(
            List.of(TITLE_KEY, REQUEST_KEY), sourceRecord(document).fields().orElseThrow().values().stream()
                .map(SourceFieldValue::key).toList()
        );
        assertEquals(
            "21 September 2026 By:: email", document.document().markup().bibliography().getFirst().fields().get(
                AccessField.REQUEST_OF
            )
        );
        assertFalse(
            document.document().markup().bibliography().getFirst().fields().containsKey(
                AccessField.BY
            )
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void keepsDescendantFieldsOutOfTheOuterRecordAndItsMask(boolean first, @TempDir Path root) {
        String written = first ? FIELDS.replace(TITLE, TITLE + "\nChild::: Descendant")
            : FIELDS + "+\n[horizontal.source-fields]\nChild::: Descendant\n";
        ParsedDocument document = read(root, SECTION + ITEM + written);
        List<SourceFieldValue> values = sourceRecord(document).fields().orElseThrow().values();
        assertEquals(List.of(TITLE_KEY, REQUEST_KEY, BY), values.stream().map(SourceFieldValue::key).toList());
        assertFalse(values.get(first ? 0 : values.size() - 1).singleLine().orElseThrow());
        assertTrue(new AuthorWording(document).text().contains("Child::: Descendant"));
    }

    @Test
    void distinguishesRepeatedIncludedFieldsByTheirNativeOccurrence(@TempDir Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("item.adoc", ITEM);
        fixtures.written("role.adoc", "[horizontal.source-fields]\n");
        fixtures.written("fields.adoc", FIELDS.replace("[horizontal.source-fields]\n", ""));
        String first = "include::item.adoc[]\ninclude::role.adoc[]\ninclude::fields.adoc[]\n\n";
        String second = ITEM.replace("record,Record", "copy,Copy") + "include::role.adoc[]\ninclude::fields.adoc[]\n";
        ParsedDocument document = read(root, SECTION + first + second + "continued\n");
        List<SourceRecord> records = document.facts().sourceRecords();
        assertEquals("email", records.getFirst().fields().orElseThrow().values().getLast().value());
        assertEquals("email\ncontinued", records.getLast().fields().orElseThrow().values().getLast().value());
        assertFalse(records.getLast().fields().orElseThrow().values().getLast().singleLine().orElseThrow());
        List<BibliographyItem> items = new BibliographyItems(document).all();
        assertEquals(
            items.getFirst().block().fields().getLast().line(), items.getLast().block().fields().getLast().line()
        );
        assertEquals(
            "email", read(root, SECTION + first + second).document().markup().bibliography().getLast().fields().get(
                AccessField.BY
            )
        );
    }

    @Test
    void keepsARecordWithoutANativeCursorFieldless(@TempDir Path root) {
        DocumentSource source = new Fixtures(root).sources("= Notes\n\n" + SECTION + ITEM + FIELDS);
        StructuralNode nativeRoot = new AsciidoctorEngine().loaded(
            source.text(),
            Options.builder().sourcemap(false).safe(SafeMode.SAFE).build(), new ArrayList<>()
        );
        List<SourceRecord> assessed = new SourceRecords(source, nativeRoot).all();
        assertEquals(1, assessed.size());
        assertTrue(assessed.getFirst().fields().isEmpty());
        assertTrue(read(root, "Only author supplied prose.\n").facts().sourceRecords().isEmpty());
    }

    private static SourceRecord sourceRecord(ParsedDocument document) {
        return document.facts().sourceRecords().getFirst();
    }

    private static ParsedDocument read(Path root, String body) {
        return new Fixtures(root).parsed("notes.adoc", "= Notes\n\n" + body, Language.ENGLISH);
    }
}
