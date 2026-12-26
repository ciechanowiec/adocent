package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
 * for name shapes and exact vocabulary spellings remain, and so do the text of a link or an image and a
 * word the prose capitalizes mid-sentence, while ordinary words still produce findings.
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
            List.of(WordingCatalog.carried().formatted(ProseSentenceMessage.COLON_CAPITAL, language, word)),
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

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Accessibility: https://example.com/guide[Guide for the Verification Service^] helps.",
            "ENGLISH|See the https://example.com/heat[Technical Manual: Heat Stress^] chapter.",
            "ENGLISH|Read the xref:other.adoc#setup[Setup: Network Options] section.",
            "ENGLISH|The diagram image:https://example.com/a.png[Deployment evolution] shows it.",
            "POLISH|Dostępność: https://example.com/p[Przewodnik po usłudze weryfikacji^] pomaga.",
            "POLISH|Zobacz rozdział https://example.com/s[Podręcznik techniczny: Stres cieplny^].",
            "POLISH|Przeczytaj sekcję xref:inny.adoc#siec[Ustawienia: Opcje sieci].",
            "POLISH|Schemat image:https://example.com/a.png[Ewolucja wdrożeń] to pokazuje."
        }
    )
    void leavesTheTextOfALinkOrAnImageAlone(Language language, String prose, @TempDir Path root) {
        assertEquals(List.of(), messages(root, prose, new Vocabulary(Set.of()), language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Take action now: Check the https://example.com/a[account page^] today.|Check",
            "ENGLISH|The https://example.com/a[account page^] says one thing: Value matters.|Value",
            "POLISH|Działaj teraz: Sprawdź https://example.com/k[stronę konta^] dzisiaj.|Sprawdź",
            "POLISH|Strona https://example.com/k[konta^] mówi jedno: Wartość ma znaczenie.|Wartość"
        }
    )
    void objectsToACapitalOutsideTheLinkBesideIt(Language language, String prose, String word, @TempDir Path root) {
        assertEquals(
            List.of(WordingCatalog.carried().formatted(ProseSentenceMessage.COLON_CAPITAL, language, word)),
            messages(root, prose, new Vocabulary(Set.of()), language)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The report goes to the Board each year. Publisher: Board of the fund.|0",
            "ENGLISH|Publisher: Board of the fund.|1",
            "ENGLISH|Note: Value one. Note: Value two.|2",
            "ENGLISH|The form carries code W next to the date. Note: W marks the row.|1",
            "POLISH|Sprawozdanie trafia co roku na Zarząd spółki. Wydawca: Zarząd spółki.|0",
            "POLISH|Wydawca: Zarząd spółki.|1",
            "POLISH|Uwaga: Wartość pierwsza. Uwaga: Wartość druga.|2",
            "POLISH|Formularz ma kod W obok daty. Uwaga: W polu jest data.|1"
        }
    )
    void leavesANameTheProseCapitalizesMidSentenceAlone(
        Language language, String prose, int expected, @TempDir Path root
    ) {
        assertEquals(expected, messages(root, prose, new Vocabulary(Set.of()), language).size());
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
