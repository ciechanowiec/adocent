package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A number that names a thing and a number that counts one, at the upstream {@code CD_NN} boundary.
 */
class IdentifyingNumberTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "CD_NN");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void acceptsANumberADeterminerIntroducesPastAModifier(@TempDir Path workspace) {
        assertEquals(
            0, findings(workspace, "The team found an absent 555 timer on the server.")
        );
    }

    @Test
    void acceptsANumberADeterminerIntroducesDirectly(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The team reviewed the 555 timer yesterday."));
    }

    @Test
    void retainsTheFindingWhereNoDeterminerIntroducesTheNumber(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "We removed 12 timer from the site."));
    }

    private static long findings(Path workspace, String prose) {
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose), NOTHING)
            .raised()
            .stream()
            .filter(finding -> RULE.equals(finding.rule()))
            .count();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
