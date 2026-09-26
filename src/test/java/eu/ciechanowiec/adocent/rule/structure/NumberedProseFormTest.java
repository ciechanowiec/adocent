package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Sentence form stays observable when the writer omits its normal marks.
 */
class NumberedProseFormTest {

    @ParameterizedTest
    @CsvSource(
        {
            "ENGLISH, participants receive materials", "ENGLISH, Participants receive materials",
            "ENGLISH, participants receive materials.", "POLISH, uczestnicy otrzymują materiały",
            "POLISH, Uczestnicy otrzymują materiały", "POLISH, uczestnicy otrzymują materiały."
        }
    )
    @SneakyThrows
    void rejectsEstablishedSentenceFormDefects(Language language, String sentence, @TempDir Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n. " + sentence + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(
            1, new NumberedParagraphs().findings(
                new DocumentParse(repository, repository.required(file), language).parsed()
            ).size()
        );
    }

    @ParameterizedTest
    @CsvSource(
        {"ENGLISH, Participants receive materials.", "POLISH, Uczestnicy otrzymują materiały."}
    )
    @SneakyThrows
    void acceptsRestoredSentenceForm(Language language, String sentence, @TempDir Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n. " + sentence + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(
            0, new NumberedParagraphs().findings(
                new DocumentParse(repository, repository.required(file), language).parsed()
            ).size()
        );
    }
}
