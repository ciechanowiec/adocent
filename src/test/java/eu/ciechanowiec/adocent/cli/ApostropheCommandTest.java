package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApostropheCommandTest {

    @ParameterizedTest
    @ValueSource(strings = {"rules: {}\n", "rules:\n  LanguageTool.APOSTROPHE_S: on\n"})
    void excludesTheRuleUnderDefaultAndExplicitOnConfiguration(String rules, @TempDir Path root) {
        String sentence = "The script matching more of the request's selectors wins.";
        CommandRun run = QualifierRetirementCommandTest.prepared(root, "en", sentence);
        run.configured("document:\n  about: |-\n" + ("== About the Document\n\n" + sentence).indent(4) + rules);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, "en"));
    }
}
