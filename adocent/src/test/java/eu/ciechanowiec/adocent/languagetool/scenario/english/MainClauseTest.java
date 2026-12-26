package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A verb continuing the main clause opened after the comma of an introductory clause. The determiner,
 * the singular noun and its own third-person verb after that comma prove the subject the matched verb
 * shares. An appositive, a relative clause, a plural or interrupted subject, and a subject with no verb
 * of its own keep the finding.
 */
class MainClauseTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "AGREEMENT_SENT_START");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "When the primary fails, the operator stops the standby's replication loop, reconfigures the"
                + " instance as a primary, and restarts it.",
            "When the primary fails, the old operator stops the loop, reconfigures the instance, and restarts it."
        }
    )
    void omitsAVerbOfTheMainClauseAfterTheIntroductoryClause(String sentence, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(sentence));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "He asked whether the black dogs, mostly dachshunds and terrier mixes, barks loudly.",
            "When the black dogs, which the owner walks daily, barks, the cat runs.",
            "He asked whether the black dogs, the dachshunds and the terriers, barks loudly.",
            "He asked whether the black dogs, the owners says, barks loudly.",
            "He asked whether the black dogs, the owner of the dachshunds says, barks loudly."
        }
    )
    void reportsAVerbNoSingularMainClauseExplains(String sentence, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(sentence));
    }
}
