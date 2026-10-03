package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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
 * Hyphenated expansion components retain their initials, formatting, scope and original locations.
 */
class HyphenatedAcronymTest {

    private static final Acronyms RULE = new Acronyms(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|An index has a _near real-time_ (NRT) portion. The NRT portion holds recent changes.",
            "ENGLISH|A near-real-time (NRT) index stores changes. The NRT index works.",
            "ENGLISH|The __near real-time (NRT)__ portion works. The NRT portion grows.",
            "ENGLISH|The near _real-time_ (NRT) portion works. The NRT portion grows.",
            "ENGLISH|The near real-time portions (NRTPs) work. The NRTPs grow.",
            "ENGLISH|The near real-time\\nportion (NRTP) works. The NRTP grows.",
            "POLISH|System ma żółto-zielony znacznik (ŻZZ). Ten ŻZZ działa.",
            "POLISH|System ma _żółto-zielony znacznik_ (ŻZZ). Ten ŻZZ działa."
        }
    )
    void acceptsHyphenatedExpansionsAndLaterUses(Language language, String prose, @TempDir Path root) {
        assertEquals(List.of(), raised(root, language, prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|2|The near real-time (XYZ) portion works. The XYZ portion grows.",
            "ENGLISH|2|The near real-portion (NRT) works. The NRT grows.",
            "ENGLISH|2|The deep-near real-time (NRT) portion works. The NRT grows.",
            "ENGLISH|2|The near real--time (NRT) portion works. The NRT grows.",
            "ENGLISH|2|The near real-time: (NRT) portion works. The NRT grows.",
            "ENGLISH|1|The NRT precedes the near real-time (NRT) portion. The NRT grows.",
            "ENGLISH|1|The near real-time (NRT) portion works.\\n\\n== Next\\n\\nThe NRT grows.",
            "ENGLISH|2|The near real-\\n\\ntime (NRT) portion works. The NRT grows.",
            "POLISH|2|System ma _żółto-czerwony znacznik_ (ŻZZ). Ten ŻZZ działa."
        }
    )
    void retainsWrongExpansionsAndScopeBoundaries(
        Language language, int expected, String prose, @TempDir Path root
    ) {
        assertEquals(expected, raised(root, language, prose).size());
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, Language language, String prose) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose.replace("\\n", "\n") + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
