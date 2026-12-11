package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Sentence form stays observable when the writer omits its normal marks.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NumberedProseFormTest {

    private final Language language;

    NumberedProseFormTest(Language language) {
        this.language = language;
    }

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

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "`convert.footnotes` in `.adocent/adocent.yaml` accepts exactly `floating` or `end`.|0",
            "`convert.footnotes` in `.adocent/adocent.yaml` accepts exactly `floating` or `end`|1",
            "participants receive materials from `.adocent/adocent.yaml`.|1"
        }
    )
    @SneakyThrows
    void leavesTheCapitalOfAnOpeningCodeLabelToItsSpelling(String item, long expected, @TempDir Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n. " + this.nativeText(item) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(
            expected, new NumberedParagraphs().findings(
                new DocumentParse(repository, repository.required(file), this.language).parsed()
            ).stream().filter(
                finding -> finding.message().equals(
                    WordingCatalog.carried().text(StructureProseMessage.NUMBERED_PROSE, this.language)
                )
            ).count()
        );
    }

    @ParameterizedTest
    @MethodSource("introductions")
    @SneakyThrows
    void distinguishesNestedGenuineListsFromAttachedProse(
        String body, long expected, @TempDir Path root
    ) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + this.nativeText(body) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        assertEquals(
            expected, new NumberedParagraphs().findings(
                new DocumentParse(repository, repository.required(file), this.language).parsed()
            ).stream().filter(
                finding -> finding.message().equals(
                    WordingCatalog.carried().text(StructureProseMessage.NUMBERED_PROSE, this.language)
                )
            ).count()
        );
    }

    private static Stream<Arguments> introductions() {
        String opening = ". The pool accepts one of these sizes:\n";
        return Stream.of(
            Arguments.of(opening + ".. large, for batch work,\n.. small, for tests.", 0L),
            Arguments.of(opening + "\nThe sizes differ.", 1L)
        );
    }

    private String nativeText(String text) {
        return this.language == Language.POLISH
            ? text.replace(" in ", " w pliku ").replace("accepts exactly", "przyjmuje dokładnie")
                .replace(" or ", " lub ").replace(
                    "participants receive materials from", "uczestnicy otrzymują materiały z"
                ).replace("The pool accepts one of these sizes", "Pula przyjmuje jeden z tych rozmiarów")
                .replace("large, for batch work", "duży, do pracy wsadowej").replace(
                    "small, for tests", "mały, do testów"
                ).replace("The sizes differ", "Rozmiary się różnią") : text;
    }
}
