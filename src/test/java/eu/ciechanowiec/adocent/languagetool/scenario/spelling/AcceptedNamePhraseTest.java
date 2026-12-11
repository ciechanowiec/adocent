package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Exact vocabulary names and independent article and grammar findings beside them.
 */
class AcceptedNamePhraseTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "EN_A_VS_AN");

    private static final RuleId REPEATED_DETERMINER = RuleId.of("LanguageTool", "DT_DT");

    private static final Vocabulary PHRASE = new Vocabulary(Set.of("An Nginx", "an Nginx"));

    @Test
    void acceptsTheCapitalizedArticleAndNamePhrase(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "An Nginx host serves the static pages.", PHRASE));
    }

    @Test
    void acceptsTheLowercaseArticleAndNamePhrase(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "The notes state that an Nginx host serves the static pages.", PHRASE)
        );
    }

    @Test
    void retainsTheFindingForOnlyTheSingleWordName(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(
                workspace,
                "An Nginx host serves the static pages.",
                new Vocabulary(Set.of("Nginx"))
            )
        );
    }

    @Test
    void retainsAGenuineArticleError(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "An university server needs a rule.", PHRASE));
    }

    @Test
    void leavesAnotherGrammarRuleIndependentOfThePhrase(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = raised(
            workspace,
            "An Nginx host arrived. The the report followed.",
            PHRASE
        );
        assertEquals(0, raised.stream().filter(finding -> RULE.equals(finding.rule())).count());
        assertTrue(raised.stream().anyMatch(finding -> REPEATED_DETERMINER.equals(finding.rule())));
    }

    private static long findings(Path workspace, String prose, Vocabulary vocabulary) {
        return raised(workspace, prose, vocabulary)
            .stream()
            .filter(finding -> RULE.equals(finding.rule()))
            .count();
    }

    private static List<LanguageToolFinding> raised(
        Path workspace, String prose, Vocabulary vocabulary
    ) {
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose), vocabulary).raised();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
