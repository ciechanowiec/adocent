package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.rule.NativeRecords;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Every source entry states its title independently of its reference label.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceTitleTest {

    private static final char NARROW_NO_BREAK = 0x202F;
    private static final char NO_BREAK = 0xA0;

    private static final String OPENED = """
        = Source Titles

        [[sources]]
        == Sources

        """;

    private static final String ENTRY = """
        . [[annual-report,Annual Report]]_Annual Report_
        [horizontal.source-fields]
        """;

    private static final String REQUEST = "Request of:: 17 September 2026\nBy:: Museum director\n";

    private final Language language;

    SourceTitleTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void checksTheOriginalTitleFieldAfterRecoveringAnUnmarkedSection(@TempDir Path root) {
        Path included = root.resolve("entry.adoc");
        String valid = "\n== Sources\n\n" + ENTRY + "Title:: Annual Report\n" + REQUEST;
        Files.writeString(included, new NativeRecords(this.language).text(valid));
        SourceWorkspace workspace = new SourceWorkspace(root, this.language);
        String text = "= Notes\n\n== Topic\n\nProse.\n\ninclude::entry.adoc[]\n";
        SourceReading control = workspace.reading(text);
        assertEquals(List.of(), new TypeSchema(control.repository()).findings(control.parsed()));
        Files.writeString(
            included, new NativeRecords(this.language).text(valid.replace("Title:: Annual Report", "Title::"))
        );
        SourceReading changed = workspace.reading(text);
        List<Finding> found = new TypeSchema(changed.repository()).findings(changed.parsed());
        assertEquals(1, found.size());
        assertEquals(this.blank(), found.getFirst().message());
        assertEquals(Path.of("entry.adoc"), found.getFirst().span().path());
        assertEquals(6, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        Files.writeString(included, new NativeRecords(this.language).text(valid));
        SourceReading restored = workspace.reading(text);
        assertEquals(List.of(), new TypeSchema(restored.repository()).findings(restored.parsed()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Request of:: 17 September 2026\nBy:: Museum director\n",
            "Type:: Web page\nURL:: https://example.invalid/report\nAccessed:: 17 September 2026\n",
            "Type:: Web page\nNot archived:: paper copy\n",
            "Type:: Web page\nArchived as:: `.adocent/resources/sources/report.html`\nSHA-256:: unknown\n"
        }
    )
    void requiresOneTitleForEverySourceClass(String fields, @TempDir Path root) {
        assertEquals(List.of(this.missing()), messages(root, fields));
        assertEquals(List.of(), messages(root, "Title:: Annual Report\n" + fields));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"", "Title::\n", "Title::   \n", "Title:: " + NO_BREAK + "\n", "Title:: " + NARROW_NO_BREAK + "\n"}
    )
    void rejectsAMissingOrBlankTitle(String title, @TempDir Path root) {
        assertEquals(
            List.of(title.isEmpty() ? this.missing() : this.blank()),
            messages(root, title + REQUEST)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Annual Report", "Museum Annual Report for 2026", "unknown"})
    void acceptsMatchingDistinctAndExplicitlyUnknownTitles(String title, @TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(
            OPENED + ENTRY + "Title:: " + title + "\n" + REQUEST
        );
        assertEquals(List.of(), new TypeSchema(reading.repository()).findings(reading.parsed()));
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.parsed()));
        assertTrue(new EntrySchema(reading.entries().getFirst()).required().contains(EntrySchema.TITLE));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "", "Type:: Web page\n", "Not archived:: paper copy\n",
            "Type:: Unsupported\nNot archived:: paper copy\n",
            "Request of:: 17 September 2026\nBy:: Museum director\nNot archived:: paper copy\n"
        }
    )
    void checksTitleEvenWhenTypeOrClassIsInvalid(String fields, @TempDir Path root) {
        assertEquals(1, messages(root, fields).stream().filter(this.missing()::equals).count());
    }

    @Test
    void keepsTitleFirst(@TempDir Path root) {
        assertEquals(
            List.of(SourceSaid.said(this.language, SourceSchemaMessage.FIELD_ORDER, "Title", this.order())),
            messages(root, REQUEST + "Title:: Annual Report\n")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Title::\n"})
    @SneakyThrows
    void reportsIncludedTitlesAtTheirOriginalLocation(String title, @TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), new NativeRecords(this.language).text(ENTRY + title + REQUEST));
        SourceReading reading = new SourceWorkspace(root, this.language).reading(OPENED + "include::entry.adoc[]\n");
        List<Finding> found = new TypeSchema(reading.repository()).findings(reading.parsed());
        assertEquals(1, found.size());
        assertEquals(Path.of("entry.adoc"), found.getFirst().span().path());
        assertEquals(title.isEmpty() ? 1 : 3, found.getFirst().span().startLine());
        assertEquals(
            title.isEmpty() ? this.missing() : this.blank(), found.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Title::\n"})
    @SneakyThrows
    void checksNativeVariantFieldsOutsideTheCanonicalSection(String title, @TempDir Path root) {
        Path included = root.resolve("entry.adoc");
        String valid = ENTRY.replace("[horizontal.source-fields]", "[horizontal,role=source-fields]")
            + "Title:: Annual Report\n" + REQUEST;
        Files.writeString(included, new NativeRecords(this.language).text(valid));
        SourceWorkspace workspace = new SourceWorkspace(root, this.language);
        String text = "= Notes\n\ninclude::entry.adoc[]\n\n[[sources]]\n== Sources\n";
        SourceReading control = workspace.reading(text);
        assertEquals(List.of(), new TypeSchema(control.repository()).findings(control.parsed()));
        Files.writeString(
            included, new NativeRecords(this.language).text(valid.replace("Title:: Annual Report\n", title))
        );
        SourceReading changed = workspace.reading(text);
        List<Finding> found = new TypeSchema(changed.repository()).findings(changed.parsed());
        assertEquals(1, found.size());
        assertEquals(
            title.isEmpty() ? this.missing() : this.blank(), found.getFirst().message()
        );
        assertEquals(Path.of("entry.adoc"), found.getFirst().span().path());
        assertEquals(title.isEmpty() ? 1 : 3, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        Files.writeString(included, new NativeRecords(this.language).text(valid));
        SourceReading restored = workspace.reading(text);
        assertEquals(List.of(), new TypeSchema(restored.repository()).findings(restored.parsed()));
    }

    private List<String> messages(Path root, String fields) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(OPENED + ENTRY + fields);
        return new TypeSchema(reading.repository()).findings(reading.parsed()).stream().map(Finding::message)
            .toList();
    }

    private String title() {
        return this.language == Language.ENGLISH ? "Title" : "Tytuł";
    }

    private String missing() {
        return SourceSaid.said(this.language, SourceSchemaMessage.TITLE_REQUIRED, this.title());
    }

    private String blank() {
        return SourceSaid.said(this.language, SourceSchemaMessage.FIELD_BLANK, this.title());
    }

    private String order() {
        return this.language == Language.ENGLISH ? "Title, Status, Request of, By"
            : "Tytuł, Status, Data zlecenia, Kanał";
    }
}
