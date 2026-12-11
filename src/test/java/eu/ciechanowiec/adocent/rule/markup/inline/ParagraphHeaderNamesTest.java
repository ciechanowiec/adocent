package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Complete names from body prose retain their capitals without licensing unrelated header words.
 */
class ParagraphHeaderNamesTest {

    private static final ParagraphHeaderCase RULE = new ParagraphHeaderCase(new Vocabulary(Set.of("JCR")));

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|0|Records live in the Unified Resource Tree. The Unified Resource Tree grows."
                + "|JCR = Unified Resource Tree",
            "ENGLISH|0|Records live in the Global Resource Access Directory."
                + "|Using Global Resource Access Directory",
            "ENGLISH|1|Records live in the Unified Resource Tree.|JCR = Unified Resource Branch",
            "ENGLISH|1|Records live in the Unified Resource Tree.|JCR = Resource Tree",
            "ENGLISH|1|Records live in the Unified Resource Tree.|JCR = Unified Resource Tree Rules",
            "ENGLISH|1|Records live in the Unified Resource Tree.|Using London Unified Resource Tree Rules",
            "ENGLISH|1|Records live in the Unified Resource Tree.|Using Tree Resources",
            "ENGLISH|1|Records live in the Unified Resource Tree.|JCR = Unified Resource Tree.",
            "ENGLISH|1|Records live in the _Unified Resource Tree_.|JCR = Unified Resource Tree",
            "ENGLISH|1|Records live in the \"Unified Resource Tree\".|JCR = Unified Resource Tree",
            "ENGLISH|1|== Unified Resource Tree|JCR = Unified Resource Tree",
            "ENGLISH|1|.Unified Resource Tree\\nA description follows.|JCR = Unified Resource Tree",
            "ENGLISH|1|The system stores records.|JCR = Unified Resource Tree",
            "POLISH|0|System tworzy Centralny Rejestr Zasobów.|JCR = Centralny Rejestr Zasobów",
            "POLISH|1|System tworzy Centralny Rejestr Zasobów.|JCR = Rejestr Zasobów",
            "ENGLISH|0|Unified Resource Tree (URT) stores records.|JCR = Unified Resource Tree",
            "ENGLISH|1|Unified Resource Tree (URL) stores records.|JCR = Unified Resource Tree",
            "ENGLISH|1|Unified Resource Tree (URT) stores records.|JCR = Resource Tree",
            "POLISH|0|Centralny Rejestr Zasobów (CRZ) przechowuje dane.|JCR = Centralny Rejestr Zasobów",
            "POLISH|1|Centralny Rejestr Zasobów (CRS) przechowuje dane.|JCR = Centralny Rejestr Zasobów",
            "POLISH|1|Centralny Rejestr Zasobów (CRZ) przechowuje dane.|JCR = Rejestr Zasobów",
            "POLISH|1|System tworzy Centralny Rejestr Zasobów."
                + "|JCR = Centralny Rejestr Zasobów Systemu"
        }
    )
    void protectsOnlyCompleteEstablishedNames(
        Language language, int expected, String prose, String header
    ) {
        assertEquals(expected, findings(this.root, language, prose + "\n\n. *" + header + "*"));
    }

    @SneakyThrows
    private static int findings(Path root, Language language, String body) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body.replace("\\n", "\n") + "\n+\nThe body follows.\n");
        ProjectRepository repository = new ProjectRepository(root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed()).size();
    }
}
