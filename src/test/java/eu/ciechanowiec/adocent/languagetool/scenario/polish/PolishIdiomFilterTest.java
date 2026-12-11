package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How two Polish idioms are read against the LanguageTool rules that misread them.
 *
 * <p>A cause opened by od starts a range rather than giving a reason, and a gdy introduced by an
 * expression already set off by a comma is punctuated. The rules' own errors, a cause given as a reason
 * and a gdy with no comma at all, keep their findings.
 */
class PolishIdiomFilterTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "PRZYCZYNA_DO|Informacja przechodzi od ogółu do szczegółu i od przyczyny do skutku.|0",
            "PRZYCZYNA_DO|Miłość Mistrza i Małgorzaty uczyń przyczyną do przyjrzenia się miłości.|1",
            "BRAK_PRZECINKA_GDY|Nagłówek ułatwia przeglądanie tekstu, na przykład gdy akapit jest długi.|0",
            "BRAK_PRZECINKA_GDY|Nagłówek ułatwia przeglądanie tekstu na przykład gdy akapit jest długi.|1",
            "BRAK_PRZECINKA_GDY|Na przykład gdy akapit jest długi, nagłówek ułatwia przeglądanie tekstu.|1",
            "BRAK_PRZECINKA_GDY|Przemysław wstąpił do domu gdy poczuł brak Przemysławki.|1"
        }
    )
    void readsAnIdiomApartFromTheErrorItResembles(String rule, String sentence, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, sentence, "LanguageTool." + rule), sentence);
    }

    @SneakyThrows
    private static long raised(Path root, String body, String rule) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        return new LanguageToolCheck(document, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().toString()))
            .count();
    }
}
