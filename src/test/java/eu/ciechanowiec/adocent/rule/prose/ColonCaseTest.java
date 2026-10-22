package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Which capitalized words after a colon the rule leaves alone.
 *
 * <p>Dictionary names retain their capitals in both document languages. The established exceptions
 * for name shapes and exact vocabulary spellings remain, while ordinary words still produce findings.
 */
class ColonCaseTest {

    private static final String NAME = "document.adoc";

    @Test
    void leavesAWordWrittenInCapitalsAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The header names one field: HTTP carries it."));
    }

    @Test
    void leavesAWordWithACapitalInsideItAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The pool names one type: HikariPool answers it."));
    }

    @Test
    void leavesAQualifiedNameAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The run reads one file: Pool.properties holds it."));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "ENGLISH, English",
            "ENGLISH, Polish",
            "ENGLISH, London",
            "ENGLISH, Alice",
            "POLISH, Warszawy",
            "POLISH, Jana"
        }
    )
    void leavesDictionaryProperNamesAlone(Language language, String name, @TempDir Path root) {
        assertEquals(
            List.of(),
            messages(root, "A name: %s.".formatted(name), new Vocabulary(Set.of()), language)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The full backup starts at 2:00, and the incremental backups at 23:00.",
            "POLISH|Kopia pełna powstaje o 2:00, a kopie przyrostowe o 23:00."
        }
    )
    void leavesAClockTimeAlone(Language language, String prose, @TempDir Path root) {
        assertEquals(List.of(), messages(root, prose, new Vocabulary(Set.of()), language));
    }

    @Test
    void retainsCommonWordFindingsBesideDictionaryNames(@TempDir Path root) {
        assertEquals(
            List.of("'Value' is a common word capitalized directly after a colon"),
            messages(
                root,
                "The parser accepts these languages: English and Polish. It reads one field: Value holds it."
            )
        );
    }

    @Test
    void objectsToACommonWordWrittenAfterAColon(@TempDir Path root) {
        assertEquals(
            List.of("'Value' is a common word capitalized directly after a colon"),
            messages(root, "The rule reads one field: Value stands after the colon.")
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Note: Among all adults, few answered.|Among",
            "ENGLISH|The rule is strict: Every request carries a token.|Every",
            "ENGLISH|One question remains: Does the service restart?|Does",
            "POLISH|Uwaga: Wśród dorosłych odpowiedziało niewielu.|Wśród",
            "POLISH|Reguła jest ścisła: Każde żądanie niesie token.|Każde",
            "POLISH|Zostaje jedno pytanie: Czy usługa się uruchomi?|Czy"
        }
    )
    void objectsToACapitalBeforeAFullSentence(Language language, String prose, String word, @TempDir Path root) {
        assertEquals(
            List.of("'%s' is a common word capitalized directly after a colon".formatted(word)),
            messages(root, prose, new Vocabulary(Set.of()), language)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Note: among all adults, few answered.",
            "ENGLISH|The rule is strict: every request carries a token.",
            "ENGLISH|NOTE: Among all adults, few answered.",
            "POLISH|Uwaga: wśród dorosłych odpowiedziało niewielu.",
            "POLISH|Reguła jest ścisła: każde żądanie niesie token.",
            "POLISH|NOTE: Wśród dorosłych odpowiedziało niewielu."
        }
    )
    void acceptsALowercaseFullSentenceAfterAColon(Language language, String prose, @TempDir Path root) {
        assertEquals(List.of(), messages(root, prose, new Vocabulary(Set.of()), language));
    }

    @Test
    void leavesAWordTheVocabularyFixesTheCaseOfAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(
                root,
                "The image carries one converter: Pandoc answers for it.",
                new Vocabulary(Set.of("Pandoc"))
            )
        );
    }

    @Test
    void preservesAPeriodThatBelongsToAVocabularyName(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(
                root, "The tool prints one name: Zzqxword.", new Vocabulary(Set.of("Zzqxword."))
            )
        );
    }

    @Test
    void objectsToAWordTheVocabularyAcceptsInEitherCase(@TempDir Path root) {
        assertEquals(
            List.of("'Servlet' is a common word capitalized directly after a colon"),
            messages(
                root,
                "The container names one component: Servlet answers for it.",
                new Vocabulary(Set.of("Servlet", "servlet"))
            )
        );
    }

    private static List<String> messages(Path root, String prose) {
        return messages(root, prose, new Vocabulary(Set.of()));
    }

    private static List<String> messages(Path root, String prose, Vocabulary vocabulary) {
        return messages(root, prose, vocabulary, Language.ENGLISH);
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose, Vocabulary vocabulary, Language language) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(file), language
        ).parsed();
        return new ColonCase(vocabulary).findings(document).stream()
            .map(Finding::message)
            .toList();
    }
}
