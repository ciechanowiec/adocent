package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A recognized journal address keeps its issuer abbreviations from the grammar check in both languages.
 */
class JournalNotationTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void omitsObjectionsThatBeginInsideARecognizedAddress(Language language, @TempDir Path root) {
        String address = "Dz. Urz. Woj. Pom. z 2018 r. poz. 102";
        String text = language == Language.POLISH ? "Uchwałę ogłoszono w " + address + ". Zmiany ogłoszono później."
            : "The resolution appeared in " + address + ". The changes appeared later.";
        int first = text.indexOf(address) + 1;
        List<LanguageToolFinding> inside = findings(root, language, text).stream().filter(
            finding -> first <= finding.finding().span().startColumn()
                && finding.finding().span().startColumn() < first + address.length()
        ).toList();
        assertEquals(List.of(), inside);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsAMisspellingBesideARecognizedAddress(Language language, @TempDir Path root) {
        String text = language == Language.POLISH
            ? "Uchwałę ogłoszono w Dz. Urz. Woj. Pom. z 2018 r. poz. 102 o towarrah."
            : "The resolution on godds appeared in Dz. Urz. Woj. Pom. z 2018 r. poz. 102.";
        assertTrue(
            findings(root, language, text).stream().anyMatch(finding -> finding.rule().name().startsWith("MORFOLOGIK"))
        );
    }

    @SneakyThrows
    private static List<LanguageToolFinding> findings(Path root, Language language, String text) {
        Path file = root.resolve("README.adoc");
        Files.writeString(file, "= Document\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised();
    }
}
