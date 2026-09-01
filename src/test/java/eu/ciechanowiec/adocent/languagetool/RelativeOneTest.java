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
 * Omitted-object relative clauses and missing {@code of} errors at the first upstream pattern's
 * boundary.
 */
class RelativeOneTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "IF_OF");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void omitsBareOneBeforeANominalSubjectAndFiniteVerb(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The plugin is one the project owner requires for every installation."
            )
        );
    }

    @Test
    void omitsTheRelativeClauseAroundReferenceAndFootnoteMarkup(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The plugin at xref:#origin[the origin] is one the vendor requires,"
                    + "footnote:evidence[The vendor requires it.] and it purges the cache."
            )
        );
    }

    @Test
    void omitsBareOneBeforeANominalSubjectAndModalVerb(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "The plugin is one the project owner may require later.")
        );
    }

    @Test
    void retainsBareOneBeforeANounPhrase(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "She is one the most talented students I know."));
    }

    @Test
    void retainsTheExplicitIfAndOffTypos(@TempDir Path workspace) {
        assertEquals(
            2,
            findings(
                workspace,
                """
                    She is one if the most talented students here.

                    She is one off the most talented students here.
                    """
            )
        );
    }

    @Test
    void retainsAnotherPatternOfTheRule(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "After a couple days, they became bored."));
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
