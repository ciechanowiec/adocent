package eu.ciechanowiec.adocent.rule.prose.reading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Where an ordinary footnote is read when its wording does not sit on the line its marker opens.
 *
 * <p>The rule fixtures read footnotes written beside their sentence. The readings checked here are the
 * ones those fixtures do not reach: a body that starts on the line after its macro, a footnote on the
 * last line of the sources, and a footnote inside a quote block, which belongs to someone else. Each
 * scenario is read in English and in Polish.
 */
class NoteProseTest {

    private static final String MACRO = "footnote:[";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The gate is open.|Interestingly, the lock was replaced in May.",
            "POLISH|Brama jest otwarta.|Co ciekawe, zamek wymieniono w maju."
        }
    )
    void readsABodyThatStartsOnTheLineAfterItsMacro(
        Language language, String sentence, String note, @TempDir Path root
    ) {
        List<ProseLine> lines = lines(root, language, sentence + MACRO + "\n" + note + "]\n");
        assertEquals(List.of(4), lines.stream().map(line -> line.written().number()).toList());
        assertEquals(0, lines.getFirst().wording().indexOf(note));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The gate is open.|Interestingly, the lock was replaced in May.",
            "POLISH|Brama jest otwarta.|Co ciekawe, zamek wymieniono w maju."
        }
    )
    void readsAFootnoteOnTheLastLineOfTheSources(Language language, String sentence, String note, @TempDir Path root) {
        List<ProseLine> lines = lines(root, language, sentence + MACRO + note + "]");
        assertEquals(List.of(3), lines.stream().map(line -> line.written().number()).toList());
        assertEquals((sentence + MACRO).length(), lines.getFirst().wording().indexOf(note));
        assertEquals(note, lines.getFirst().wording().strip());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The gate is open.|Interestingly, the lock was replaced in May.",
            "POLISH|Brama jest otwarta.|Co ciekawe, zamek wymieniono w maju."
        }
    )
    void leavesAFootnoteInsideAQuoteBlockUnread(Language language, String sentence, String note, @TempDir Path root) {
        String outside = sentence + MACRO + note + "]\n\n";
        List<ProseLine> lines = lines(
            root, language, outside + "[quote]\n____\n" + sentence + MACRO + note + "]\n____\n"
        );
        assertEquals(List.of(3), lines.stream().map(line -> line.written().number()).toList());
    }

    @SneakyThrows
    private static List<ProseLine> lines(Path root, Language language, String body) {
        Path input = root.resolve(language == Language.POLISH ? "notes.pl.adoc" : "notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new NoteProse(new DocumentParse(repository, repository.required(input), language).parsed()).lines();
    }
}
