package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The verb {@code opt} told apart from {@code opts} written for {@code options}.
 *
 * <p>The verb takes {@code out}, {@code in} or {@code into} after it, and the shortened noun is
 * reported wherever else it stands.
 */
class OptedVerbTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A constructor parameter opts out with the attribute `injectionStrategy = InjectionStrategy.OPTIONAL`.",
            "The user opts in to the newsletter.",
            "The service opts into tracing."
        }
    )
    void leavesThePhrasalVerb(String sentence, @TempDir Path root) {
        assertEquals(List.of(), raised(root, sentence));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pass the opts to the parser.", "The parser reads opts first."})
    void reportsTheShortenedNoun(String sentence, @TempDir Path root) {
        assertEquals(
            List.of("'opts' shortens a word that prose writes out as 'options'"),
            raised(root, sentence).stream().map(Finding::message).toList()
        );
    }

    @Test
    void stillReportsAPolishClipping(@TempDir Path root) {
        assertEquals(1, new PolishText(root).checked(new Abbreviations(), "Pobierz kod z repo projektu.").size());
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, String sentence) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + sentence + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new Abbreviations().findings(
            new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed()
        );
    }
}
