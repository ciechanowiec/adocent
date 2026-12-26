package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.Checkout;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The adocent source repository is itself a project repository, so its own controlled files have to
 * carry the bytes the JAR ships. A drift here would mean the guideline a reader sees in
 * this repository is not the one adocent writes into anyone else's.
 */
class RepositoryOwnControlledFilesTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".editorconfig",
            ".gitattributes",
            "README-guideline-writing.adoc",
            "README-guideline-writing.pl.adoc",
            ".agents/skills/guideline-review/SKILL.md",
            ".agents/skills/guideline-review/agents/openai.yaml",
            ".agents/skills/guideline-review/rules.md",
            ".agents/skills/guideline-review/rules.pl.md"
        }
    )
    void matchesTheInitializationResourceByteForByte(String relative) {
        Path own = Checkout.resolved(relative);
        assertTrue(new InitializationResource(relative).matches(own), relative);
    }

    @Test
    void holdsEveryLinkOfTheLayout() {
        ProjectRepository own = new ProjectRepository(Checkout.root());
        assertDoesNotThrow(() -> ProjectLayout.links(own).forEach(ControlledLink::verified));
    }
}
