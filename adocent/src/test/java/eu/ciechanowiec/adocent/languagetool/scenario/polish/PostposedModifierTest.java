package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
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
 * How the Polish agreement rule reads a modifier that follows its own noun.
 *
 * <p>A participle set off by a comma after its noun belongs to that noun, so the noun and adjective after
 * it form a phrase of their own. A modifier after a verb, or after a noun it does not agree with even
 * across a comma, stays the first of three words that must agree.
 */
class PostposedModifierTest {

    private static final String RULE = "LanguageTool.ADJ_SUBST_ADJ_UNIFY";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Nadawcę wskazuje się za pomocą adresu, poprzedzonego nazwą wyświetlaną, jeśli źródło ją zawiera.|0",
            "Sosna jest duży drzewem iglastym.|1",
            "Duży drzewem iglastym.|1",
            "Mam samochód, czerwonego kołem tylną.|1"
        }
    )
    void readsAModifierAgreeingWithTheNounBeforeItAsThatNouns(String sentence, int expected, @TempDir Path root) {
        assertEquals(expected, unified(root, sentence).size(), sentence);
    }

    @SneakyThrows
    private static List<LanguageToolFinding> unified(Path root, String body) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        return new LanguageToolCheck(document, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> RULE.equals(finding.rule().toString()))
            .toList();
    }
}
