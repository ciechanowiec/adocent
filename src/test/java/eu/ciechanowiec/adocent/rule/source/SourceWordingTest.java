package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RecordType;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.citation.CitationChecks;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SourceWordingTest {

    private static final String EMAIL = """
        Tytuł:: Potwierdzenie dostawy
        Typ:: Wiadomość e-mail
        Nadawca:: anna@example.com
        Wysłano:: 22 września 2026 r. 14:05 +02:00
        Status:: końcowy, wysłano
        Nie zarchiwizowano:: papierowy wydruk
        """;

    @Test
    void readsPolishFieldsAsTheSameEmailSchema(@TempDir Path root) {
        ParsedDocument parsed = read(root, EMAIL);
        assertEquals(Optional.of(RecordType.EMAIL), parsed.document().markup().bibliography().getFirst().type());
        assertEquals(SourceClass.NOT_ARCHIVABLE, parsed.document().markup().bibliography().getFirst().sourceClass());
        assertEquals(List.of(), new SourceWording().findings(parsed));
        assertEquals(List.of(), new TypeSchema(new ProjectRepository(root)).findings(parsed));
        assertEquals(List.of(), new FieldSchema(new ProjectRepository(root)).findings(parsed));
    }

    @Test
    void reportsWrongWordingWithoutHidingTheTimestampShape(@TempDir Path root) {
        ParsedDocument parsed = read(
            root, EMAIL.replace("Wysłano:: 22 września 2026 r. 14:05 +02:00", "Sent on:: broken")
        );
        assertEquals(1, new SourceWording().findings(parsed).size());
        assertTrue(new SourceWording().findings(parsed).getFirst().message().contains("Wysłano"));
        assertEquals(1, new FieldSchema(new ProjectRepository(root)).findings(parsed).size());
    }

    @Test
    void rejectsMixedLanguageDuplicatesAndKeepsTheFirstValue(@TempDir Path root) {
        ParsedDocument parsed = read(
            root, EMAIL.replace(
                "Tytuł:: Potwierdzenie dostawy", "Tytuł:: Potwierdzenie dostawy\nTitle:: Different title"
            )
        );
        assertTrue(
            CitationChecks.all(
                new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), Language.POLISH)
            ).stream().filter(check -> "BibliographyFormat".equals(check.id().name()))
                .flatMap(check -> check.findings(parsed).stream()).anyMatch(
                    finding -> finding.message().contains("występuje w pozycji dwa razy")
                )
        );
        assertEquals(
            "Potwierdzenie dostawy", parsed.document().markup().bibliography().getFirst().fields().get(
                CommonField.TITLE
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"nie ustalono", "unknown"})
    void retainsUnknownValueSemanticsWhileCheckingItsLanguage(String value, @TempDir Path root) {
        ParsedDocument parsed = read(root, EMAIL.replace("anna@example.com", value));
        assertEquals(List.of(), new FieldSchema(new ProjectRepository(root)).findings(parsed));
        assertEquals("unknown".equals(value) ? 1 : 0, new SourceWording().findings(parsed).size());
    }

    @Test
    void reportsTypeAndStatusLanguageIndependently(@TempDir Path root) {
        ParsedDocument parsed = read(
            root, EMAIL.replace("Wiadomość e-mail", "Email").replace("końcowy", "final")
        );
        assertEquals(2, new SourceWording().findings(parsed).size());
        assertEquals(List.of(), new TypeSchema(new ProjectRepository(root)).findings(parsed));
    }

    @Test
    @SneakyThrows
    void retainsTheIncludedFieldLocation(@TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), EMAIL.replace("Wysłano", "Sent on"));
        ParsedDocument parsed = read(root, "include::entry.adoc[]\n");
        assertEquals(Path.of("entry.adoc"), new SourceWording().findings(parsed).getFirst().span().path());
    }

    @SneakyThrows
    private static ParsedDocument read(Path root, String fields) {
        Path file = root.resolve("record.adoc");
        Files.writeString(
            file, "= Record\n\n[[sources]]\n== Źródła\n\n. [[record,Rekord]]_Rekord_\n[horizontal.source-fields]\n"
                + fields
        );
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
    }
}
