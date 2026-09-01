package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Coordinated noun modifiers and genuine singular-head agreement errors at the upstream
 * {@code MANY_NN} boundary.
 */
class CoordinatedNounModifiersTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "MANY_NN");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String CONTEXT
        = " between March and May, and the May column covers twenty days.";

    @Test
    void omitsCoordinatedModifiersBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Several redirect and error counts rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsAnAmpersandCoordinationBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Several redirect & error counts rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsTheCoordinatedModifiersInsideAListItem(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                ". Several redirect and error counts rose sharply"
                    + CONTEXT
                    + "footnote:evidence[Supporting evidence.]"
            )
        );
    }

    @Test
    void retainsASingularNounWithoutCoordination(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(
                workspace,
                "Several redirect occurred" + CONTEXT + " The Zzzxqq report arrived."
            )
        );
    }

    @Test
    void retainsACoordinatedSingularHead(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(workspace, "Several redirect and error count rose sharply" + CONTEXT)
        );
    }

    private static long findings(Path workspace, String prose) {
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose), NOTHING)
            .raised()
            .stream()
            .filter(finding -> RULE.equals(finding.rule()))
            .count();
    }

    @SneakyThrows
    private static Document parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }
}
