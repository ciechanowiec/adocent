package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MarkedControlLabelTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Choose the _Sign in_ button.", "Choose the __Sign in__ button.",
            "The page shows a _Sign in_ button.", "The _Sign in_ link opens the page.",
            "Choose the _Sign up_ button.", "Choose the _Sign In_ button.",
            "[[account]]The _account control_ shows a _Sign in_ button."
        }
    )
    void acceptsMarkedSignInAndSignUpControls(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, "SIGN_UP_HYPHEN", prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Choose the _Sign out_ item.", "Choose the __Sign out__ menu item.",
            "The menu has a _Sign out_ item.", "The _Sign out_ item starts the flow.",
            "The _Sign out_ command closes the session.", "Choose the _Back up_ option.",
            "Choose the _Sign up_ button.", "Choose the xref:#sign-out[_Sign out_] item."
        }
    )
    void acceptsMarkedPhrasalVerbControls(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, "VERB_NOUN_CONFUSION", prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The sign in button is blue.", "The Sign in button is blue.",
            "The _sign in_ button is blue.", "The _Sign in_ process takes time.",
            "The _Sign in button_ is blue.", "The sign up takes time."
        }
    )
    void retainsOrdinarySignInAndSignUpNouns(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, "SIGN_UP_HYPHEN", prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The sign out takes time.", "The Sign out item is blue.",
            "The _sign out_ item is blue.", "The _Sign out_ process takes time.",
            "The _Sign out item_ is blue.", "The _Sign out_ itemization takes time.",
            "A warm up is required before every workout session."
        }
    )
    void retainsOrdinaryPhrasalVerbNouns(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, "VERB_NOUN_CONFUSION", prose));
    }

    @Test
    void keepsAnUnmarkedNounBesideAMarkedLabel(@TempDir Path workspace) {
        assertEquals(
            1, findings(workspace, "SIGN_UP_HYPHEN", "The _Sign in_ button starts the sign in process.")
        );
    }

    @Test
    void keepsSpellingChecksInsideControlLabels(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "MORFOLOGIK_RULE_EN_US", "Choose the _Zzzxqq out_ button."));
    }

    private static long findings(Path workspace, String rule, String prose) {
        return new EnglishFindings(workspace, RuleId.of("LanguageTool", rule)).count(prose);
    }
}
