package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Sentence boundaries change the readability denominator without losing any authored word.
 */
class SentenceBoundaryMeasureTest {

    private static final int WORDS = 5;

    private static final int SENTENCES = 2;

    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/measurements.csv")
    @SneakyThrows
    void measuresBothSentencesAndEveryWord(
        Language language, String written, double index, @TempDir Path workspace
    ) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + written + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        assertEquals(new ProseMeasure(WORDS, SENTENCES, index), ProseMeasure.of(parsed));
    }
}
