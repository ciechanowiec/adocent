package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.PublicationField;
import eu.ciechanowiec.adocent.facts.term.WrittenType;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceRecords;
import eu.ciechanowiec.adocent.rule.source.entry.SourceTypes;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PublicationFieldsTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsOptionalEditorAndVolumeWithTheirLocalizedLabels(Language language, @TempDir Path root) {
        WordingCatalog wording = WordingCatalog.carried();
        for (String volume : List.of("t. 1", "t. 17A", "t. 99Z")) {
            assertPublicationVolume(root, language, volume);
        }
        assertEquals(List.of(), findings(reading(root, language, "")));
        assertEquals("Editor", wording.text(PublicationField.EDITOR, Language.ENGLISH));
        assertEquals("Redaktor", wording.text(PublicationField.EDITOR, Language.POLISH));
        assertEquals("Volume", wording.text(PublicationField.VOLUME, Language.ENGLISH));
        assertEquals("Tom", wording.text(PublicationField.VOLUME, Language.POLISH));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsBlankUnknownAndMisorderedOptionalFields(Language language, @TempDir Path root) {
        for (PublicationField name : List.of(PublicationField.EDITOR, PublicationField.VOLUME)) {
            assertRejectedValues(root, language, name);
        }
        String fields = field(PublicationField.VOLUME, "t. 17A", language)
            + field(PublicationField.EDITOR, "Jan Nowak", language);
        List<Finding> found = findings(reading(root, language, fields));
        assertEquals(1, found.size());
        assertTrue(
            found.getFirst().message().contains(language == Language.ENGLISH ? "out of order" : "w złej kolejności")
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void admitsNeitherFieldOnAnyOtherSourceType(Language language) {
        for (SourceTypes type : SourceRecords.types()) {
            assertFieldsScoped(type, language);
        }
    }

    private static void assertRejectedValues(Path root, Language language, PublicationField name) {
        for (String value : List.of("", "\t", WordingCatalog.carried().text(MarkerWording.UNKNOWN, language))) {
            assertEquals(1, findings(reading(root, language, field(name, value, language))).size());
        }
    }

    private static void assertFieldsScoped(SourceTypes type, Language language) {
        for (PublicationField field : List.of(PublicationField.EDITOR, PublicationField.VOLUME)) {
            boolean present = type.fields().stream().anyMatch(item -> item.key() == field);
            assertEquals(type.name() == WrittenType.PUBLICATION, present, type.name().id());
            assertEquals(
                field, WordingCatalog.carried().field(WordingCatalog.carried().text(field, language)).orElseThrow()
            );
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsOrdinaryMisspellingsBesideVolumeNotation(Language language, @TempDir Path root) {
        String unknown = language == Language.POLISH ? "zzzniewyraz" : "zzznonword";
        String line = (language == Language.POLISH ? "Opis: t. 17A oraz " : "Text: t. 17A and ") + unknown + ".";
        SourceReading reading = new SourceWorkspace(root, language).reading("= Document\n\n" + line + "\n");
        List<LanguageToolFinding> found = new LanguageToolCheck(
            reading.parsed(), new Vocabulary(Set.of())
        ).raised();
        assertTrue(
            found.stream().anyMatch(
                item -> item.rule().name().startsWith("MORFOLOGIK_RULE_")
                    && item.finding().span().startColumn() == line.indexOf(unknown) + 1
                    && item.finding().span().endColumn() == line.indexOf(unknown) + unknown.length()
            ), found.toString()
        );
    }

    @Test
    void keepsThePolishVolumeSpellingObjectionOutsideARecord(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, Language.POLISH)
            .reading("= Dokument\n\nOpis: t. 17A.\n");
        List<LanguageToolFinding> found = new LanguageToolCheck(
            reading.parsed(), new Vocabulary(Set.of())
        ).raised();
        assertEquals(1, found.size());
        assertEquals("MORFOLOGIK_RULE_PL_PL", found.getFirst().rule().name());
        assertEquals("Opis: t. ".length() + 1, found.getFirst().finding().span().startColumn());
        assertEquals("Opis: t. 17A".length(), found.getFirst().finding().span().endColumn());
    }

    private static String field(PublicationField name, String value, Language language) {
        return WordingCatalog.carried().text(name, language) + ":: " + value + "\n";
    }

    private static SourceReading reading(Path root, Language language, String fields) {
        String opening = language == Language.POLISH
            ? """
                = Dokument

                [bibliography]
                == Źródła

                . [[record,Źródło]]_Źródło_
                [horizontal.source-fields]
                Tytuł:: Źródło
                Typ:: Publikacja
                Autorzy:: Jan Nowak
                """
            : """
                = Document

                [bibliography]
                == Sources

                . [[record,Source]]_Source_
                [horizontal.source-fields]
                Title:: Source
                Type:: Publication
                Authors:: Jan Nowak
                """;
        String ending = language == Language.POLISH
            ? "Nie zarchiwizowano:: egzemplarz papierowy\n" : "Not archived:: paper copy\n";
        return new SourceWorkspace(root, language).reading(opening + fields + ending);
    }

    private static List<Finding> findings(SourceReading reading) {
        return Stream.of(new TypeSchema(reading.repository()), new FieldSchema(reading.repository()))
            .flatMap(check -> check.findings(reading.parsed()).stream()).toList();
    }

    private static void assertPublicationVolume(Path root, Language language, String volume) {
        String fields = field(PublicationField.EDITOR, "Jan Nowak", language)
            + field(PublicationField.VOLUME, volume, language);
        SourceReading reading = reading(root, language, fields);
        assertEquals(List.of(), findings(reading));
        assertEquals("Jan Nowak", reading.entries().getFirst().fields().get(PublicationField.EDITOR));
        assertEquals(volume, reading.entries().getFirst().fields().get(PublicationField.VOLUME));
        assertEquals(
            List.of(), new LanguageToolCheck(reading.parsed(), new Vocabulary(Set.of())).raised()
        );
    }
}
