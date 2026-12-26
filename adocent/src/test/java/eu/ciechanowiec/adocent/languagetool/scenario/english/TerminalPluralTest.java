package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TerminalPluralTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "SEVERAL_OTHER");

    @ParameterizedTest
    @ValueSource(strings = {"All other paths", "All other files", "All other runs", "All other paths."})
    void acceptsATerminalPluralNounInProseAndInAnIndependentCell(String text, @TempDir Path root) {
        EnglishFindings findings = new EnglishFindings(root, RULE);
        assertEquals(0, findings.count(text));
        assertEquals(0, findings.count("[cols=\"1,1\"]\n|===\n|" + text + " |Allowed\n|==="));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Several other.", "Tom and several other did a great job.", "All other path"})
    void retainsMissingNounsAndSingularControls(String text, @TempDir Path root) {
        EnglishFindings findings = new EnglishFindings(root, RULE);
        assertEquals(1, findings.count(text));
        assertEquals(1, findings.count("[cols=\"1,1\"]\n|===\n|" + text + " |Allowed\n|==="));
    }
}
