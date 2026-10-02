package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A Polish heading reads its later words the way a paragraph header does.
 *
 * <p>The dictionary reads {@code Reguły} and {@code Zasady} as surnames as well as ordinary nouns, so
 * a name reading alone keeps no capital. A word known only as a name and a spelling the document's
 * prose capitalizes by choice keep theirs.
 */
class HeadingSentenceCaseTest {

    private static final HeadingSentenceCase CASING = new HeadingSentenceCase(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wyjątki od Reguły|Klient opłaca fakturę.|1",
            "Płatności i Zasady|Klient opłaca fakturę.|1",
            "Zasady Płatności|Klient opłaca fakturę.|1",
            "Wyjątki od reguły|Klient opłaca fakturę.|0",
            "Podróż do Londynu|Klient opłaca fakturę.|0",
            "Biuro w Warszawie|Klient opłaca fakturę.|1",
            "Biuro w Warszawie|Oddział w Warszawie działa od rana.|0"
        }
    )
    void readsLaterWordsAgainstTheDictionaryAndTheProse(
        String heading, String prose, int expected, @TempDir Path root
    ) {
        assertEquals(expected, raised(root, prose + "\n\n== " + heading + "\n\nSerwer zapisuje plik.").size());
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, String body) {
        Path file = root.resolve("dokument.adoc");
        Files.writeString(file, "= Tytuł dokumentu\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return CASING.findings(new DocumentParse(repository, repository.required(file), Language.POLISH).parsed());
    }
}
