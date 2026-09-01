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
 * Possessive {@code its} wording and contraction errors around the upstream rule's boundaries.
 */
class PossessiveItsTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "ITS_TO_IT_S");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void omitsAPossessiveBeforeANounSubtype(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "With its vulnerability scanner off, the plugin establishes no active check."
            )
        );
    }

    @Test
    void omitsItsOwnEvenWhenFootnoteMarkupChangesTheChunk(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The server keeps a schedule of its own.footnote:evidence[Supporting evidence.]"
            )
        );
    }

    @Test
    void retainsTheGenuineContractionPatterns(@TempDir Path workspace) {
        assertEquals(
            4,
            findings(
                workspace,
                """
                    If you don't understand it, its because you missed the context.

                    I have to do laundry while its still sunny.

                    In a village its impossible.

                    I enjoy skiing, but its just not my cup of tea.
                    """
            )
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
