package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The sentences the wording rules read are the sentences the document is split into.
 *
 * <p>A sentence whose last word ends in letters that follow an accented letter, such as an
 * abbreviation would, still ends there, in English and in Polish alike.
 */
class AuthoredSentenceTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|We invited Noël.|I accepted.", "ENGLISH|We invited Noel.|I accepted.",
            "POLISH|To jest kłam.|Raport jest gotowy.", "POLISH|Zobacz przykład.|Raport jest gotowy.",
            "POLISH|Kot zjadł.|Raport jest gotowy."
        }
    )
    @SneakyThrows
    void endsASentenceAfterAWordWithAnAccentedLetter(
        Language language, String first, String second, @TempDir Path root
    ) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + first + " " + second + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(
            List.of(first, second),
            AuthoredSentence.of(new DocumentParse(repository, repository.required(file), language).parsed())
                .stream()
                .map(sentence -> sentence.text().strip())
                .toList()
        );
    }
}
