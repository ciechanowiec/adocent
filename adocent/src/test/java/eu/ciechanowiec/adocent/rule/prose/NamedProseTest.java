package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.precision.Nonwords;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Lexical prose findings inside and outside exact project names.
 */
class NamedProseTest {

    private static final String NAME = "Irregardless Records";

    private static final Vocabulary NAMED = new Vocabulary(Set.of(NAME));

    @Test
    void omitsEveryFindingInsideTheCompleteName(@TempDir Path workspace) {
        assertEquals(
            1, new Nonwords().findings(parsed(workspace, "Irregardless Records released the album.")).size()
        );
        assertEquals(0, findings(workspace, "Irregardless Records released the album."));
    }

    @Test
    void retainsTheSameWordsAsOrdinaryProse(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The editor wrote irregardless of the outcome."));
    }

    @Test
    void retainsTheWordsInsideAPartialName(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The Irregardless label released the album."));
    }

    @Test
    void leavesAMultilineFindingOutsideASingleLineName(@TempDir Path workspace) {
        ParsedDocument document = parsed(workspace, "Irregardless Records released the album.");
        NamedProse named = new NamedProse(new Nonwords(), NAMED);
        assertTrue(
            named.outside(document.document(), new SourceSpan(Path.of("README.adoc"), 3, 1, 4, 8))
        );
    }

    private static long findings(Path workspace, String prose) {
        ParsedDocument document = parsed(workspace, prose);
        return Stream.of(new Nonwords())
            .map(NamedProseTest::named)
            .mapToLong(check -> check.findings(document).size())
            .sum();
    }

    private static BuiltInCheck named(BuiltInCheck check) {
        return new NamedProse(check, NAMED);
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
