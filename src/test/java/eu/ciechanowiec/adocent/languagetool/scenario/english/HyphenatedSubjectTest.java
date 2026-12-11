package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Hyphenated noun subjects and genuine verb errors at the upstream {@code SIGN_IN} boundary.
 */
class HyphenatedSubjectTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "SIGN_IN");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "After a password reset, the next sign-in asks for the code.",
            "The next sign-in asks for the code.",
            "Then the next sign-in asks for the code.",
            "The codes no longer work, and the next sign-in asks for the code.",
            "The sign-in asks for the code.",
            "Every sign-in asks for a code.",
            "The next sign-in requires the code.",
            "The next sign-in still asks for the code.",
            "The next sign-in usually asks for the code.",
            "Your next sign-in asks for the code.",
            "This sign-in asks for the code.",
            "The next log-in asks for the code.",
            "The next sign-up asks for the code.",
            "The next _sign-in_ asks for the code.",
            "The next https://example.org/login[sign-in] asks for the code.",
            "The next sign-in\nasks for the code.",
            "The password has changed. The next sign-in asks for the code."
        }
    )
    void acceptsDeterminedNounSubjectsWithTheirOwnPredicate(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "You need to sign-in somewhere.",
            "You must sign-in to your account.",
            "Then sign-in to your account.",
            "You should sign-in before the next request asks for the code.",
            "The users must sign-in before the next request asks for the code.",
            "The poor sign-in to collect assistance."
        }
    )
    void retainsHyphenatedVerbFindings(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
