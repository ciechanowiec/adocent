package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class OxfordClauseCommandTest {

    private static final String RULE = "LanguageTool.OXFORD_NEW_CLAUSE";

    @ParameterizedTest
    @ValueSource(strings = {"rules: {}\n", "rules:\n  LanguageTool.OXFORD_NEW_CLAUSE: on\n"})
    void excludesTheUnfinishedPatternUnderDefaultAndExplicitOnConfiguration(String rules, @TempDir Path root) {
        String sentence = "The branding sets the logo, colors, background image, and header and footer styles"
            + " to those of the Website.";
        assertEquals(List.of(), findings(root, rules, sentence));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rules: {}\n", "rules:\n  LanguageTool.OXFORD_NEW_CLAUSE: on\n"})
    void explainsTheRetainedClauseFindingAtTheListBoundary(String rules, @TempDir Path root) {
        String sentence = "The export contains documents, images, and videos and this is sufficient for the review.";
        List<JsonNode> raised = findings(root, rules, sentence);
        assertEquals(1, raised.size());
        JsonNode finding = raised.getFirst();
        assertEquals("bibliography/entry.adoc", finding.get("path").asString());
        assertEquals(sentence.indexOf("videos") + 1, finding.get("column").asInt());
        assertEquals(
            "Consider adding a comma before 'and' to separate the completed list from the following clause,"
                + " which has its own subject and verb.", finding.get("message").asString()
        );
    }

    private static List<JsonNode> findings(Path root, String rules, String sentence) {
        CommandRun run = SentenceProject.prepared(root, "en", sentence);
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + rules);
        return LintAnswer.findings(run, "en").stream()
            .filter(finding -> RULE.equals(finding.get("rule").asString())).toList();
    }
}
