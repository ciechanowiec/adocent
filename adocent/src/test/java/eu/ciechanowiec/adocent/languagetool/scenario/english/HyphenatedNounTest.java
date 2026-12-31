package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Hyphenated nouns and genuine verb errors at the upstream {@code SIGN_IN} boundary.
 */
class HyphenatedNounTest {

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

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The audit trail is the record of one sign-in that the application keeps.",
            "The trail records one sign-in that the application keeps.",
            "The one sign-in that the application keeps is the last.",
            "One sign-in that fails locks the account.",
            "The trail records one sign-in that usually fails.",
            "The trail is the record of one sign-in that you made.",
            "The page shows one sign-in that the vendor made.",
            "The trail records one recent sign-in that the application keeps.",
            "The trail is the record of one log-in that the application keeps.",
            "The trail is the record of one sign-up that the application keeps.",
            "The trail is the record of one sign-off that the application keeps."
        }
    )
    void acceptsOneCountedNounWithARelativeClause(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Members of team one sign-in that way.",
            "Members of team one sign-in that same evening.",
            "Members of team one sign-in that evening the application starts.",
            "Members of team one sign-in that often.",
            "Members of team one sign-in that quickly after the application starts.",
            "In step one sign-in to your account.",
            "One must sign-in that way.",
            "The trail records one sign-in that the log."
        }
    )
    void retainsTheFindingWhenNoRelativeClauseFollowsOne(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
