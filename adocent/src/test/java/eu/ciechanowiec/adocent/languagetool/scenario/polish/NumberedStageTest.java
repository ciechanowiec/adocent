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
 * A Roman stage number does not turn a following Polish preposition into a century.
 */
class NumberedStageTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "== Koszt etapu IV w planie|0",
            "Koszt etapu IV w planie.|0",
            "Koszt etapu VI w planie.|0",
            "Etap IV w planie.|0",
            "W IV w powstała osada.|1",
            "IV w powstała osada.|1",
            "W IV w. powstała osada.|0",
            "Po zakończeniu etapu w IV w powstała osada.|1",
            "Koszt etapu IV w planie. W IV w powstała osada.|1",
            "Koszt etapu IV w planie, np jutro.|1"
        }
    )
    @SneakyThrows
    void distinguishesStagesFromCenturies(String body, int expected, @TempDir Path root) {
        Path input = root.resolve("heading.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        long count = new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> "LanguageTool.SKROTY_Z_KROPKA".equals(finding.rule().toString())).count();
        assertEquals(expected, count, body);
    }
}
