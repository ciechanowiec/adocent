package eu.ciechanowiec.adocent.rule.structure.list;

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
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The introduction of a list is the last sentence of the paragraph before it, in English and Polish.
 *
 * <p>A sentence that ends after an accented letter still ends there, so it is not read as part of the
 * introduction that follows it.
 */
class IntroductionWordingTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|We invited Noël.|The list holds:", "ENGLISH|We invited Noel.|The list holds:",
            "POLISH|To jest kłam.|Lista obejmuje:", "POLISH|Zobacz przykład.|Lista obejmuje:",
            "POLISH|Kot zjadł.|Lista obejmuje:"
        }
    )
    void readsOnlyTheLastSentenceOfTheParagraph(
        Language language, String before, String introduction, @TempDir Path root
    ) {
        ParsedDocument parsed = parsed(root, before + " " + introduction + "\n\n* first item\n* second item", language);
        assertEquals(
            introduction,
            IntroductionWording.of(parsed.document().body().paragraphs().getFirst(), parsed).live().strip()
        );
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
