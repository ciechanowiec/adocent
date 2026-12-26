package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ApostropheCommandTest {

    @ParameterizedTest
    @ValueSource(strings = {"rules: {}\n", "rules:\n  LanguageTool.APOSTROPHE_S: on\n"})
    void excludesTheRuleUnderDefaultAndExplicitOnConfiguration(String rules, @TempDir Path root) {
        String sentence = "The script matching more of the request's selectors wins.";
        CommandRun run = SentenceProject.prepared(root, "en", sentence);
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + rules);
        assertEquals(List.of(), LintAnswer.findings(run, "en"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rules: {}\n", "rules:\n  LanguageTool.POSSESSIVE_APOSTROPHE: on\n"})
    void excludesPossessiveApostropheWhileRetainingSpelling(String rules, @TempDir Path root) {
        String sentence = "We opened the official results application."
            + " The Zzzxqq document includes the presidents speech.";
        CommandRun run = SentenceProject.prepared(root, "en", sentence);
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + rules);
        List<JsonNode> findings = LintAnswer.findings(run, "en");
        List<String> identifiers = findings.stream().map(node -> node.get("rule").asString()).toList();
        assertFalse(identifiers.contains("LanguageTool.POSSESSIVE_APOSTROPHE"));
        assertTrue(identifiers.contains("LanguageTool.MORFOLOGIK_RULE_EN_US"));
    }
}
