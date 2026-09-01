package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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

    private static final String NAME = "Really Simple Security";

    private static final Vocabulary NAMED = new Vocabulary(Set.of(NAME));

    @Test
    void omitsEveryFindingInsideTheCompleteName(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "Really Simple Security protects the site."));
    }

    @Test
    void retainsTheSameWordsAsOrdinaryProse(@TempDir Path workspace) {
        assertEquals(2, findings(workspace, "The task is really simple."));
    }

    @Test
    void retainsTheWordsInsideAPartialName(@TempDir Path workspace) {
        assertEquals(2, findings(workspace, "A Really Simple task failed."));
    }

    @Test
    void leavesAMultilineFindingOutsideASingleLineName(@TempDir Path workspace) {
        Document document = parsed(workspace, "Really Simple Security protects the site.");
        NamedProse named = new NamedProse(new Patronizing(), NAMED);
        assertTrue(
            named.outside(document, new SourceSpan(Path.of("README.adoc"), 3, 1, 4, 8))
        );
    }

    private static long findings(Path workspace, String prose) {
        Document document = parsed(workspace, prose);
        return Stream.of(new Patronizing(), new RedundantQualifiers())
            .map(NamedProseTest::named)
            .mapToLong(check -> check.findings(document).size())
            .sum();
    }

    private static BuiltInCheck named(BuiltInCheck check) {
        return new NamedProse(check, NAMED);
    }

    @SneakyThrows
    private static Document parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }
}
