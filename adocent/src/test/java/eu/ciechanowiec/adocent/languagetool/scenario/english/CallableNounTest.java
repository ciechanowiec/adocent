package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Callable is a computing noun. Other adjectives and independent article errors stay checked.
 */
class CallableNounTest {

    private static final RuleId MISSING_NOUN = RuleId.of("LanguageTool", "DT_JJ_NO_NOUN");

    private static final RuleId ARTICLE = RuleId.of("LanguageTool", "EN_A_VS_AN");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A callable is a construct that can be invoked.",
            "A callable doesn't return null.",
            "The report states that a callable is registered."
        }
    )
    void acceptsCallableAsTheNounOfTheMarkedPhrase(String prose, @TempDir Path workspace) {
        assertEquals(0, new EnglishFindings(workspace, MISSING_NOUN).count(prose));
    }

    @Test
    void acceptsAnItalicizedDefinitionAndItsLinkedNounUse(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, MISSING_NOUN).count(
                """
                    A [[callable]]_callable_ is a construct that can be invoked.

                    A xref:#callable[callable] doesn't return null.
                    """
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "An absurd is making the process fail.",
            "A callable is registered, and a beautiful is ready.",
            "A beautiful is ready."
        }
    )
    void retainsAnAdjectiveWithoutItsNoun(String prose, @TempDir Path workspace) {
        assertEquals(1, new EnglishFindings(workspace, MISSING_NOUN).count(prose));
    }

    @Test
    void retainsTheWrongArticleBeforeCallable(@TempDir Path workspace) {
        assertEquals(1, new EnglishFindings(workspace, ARTICLE).count("An callable is registered."));
        assertEquals(0, new EnglishFindings(workspace, MISSING_NOUN).count("An callable is registered."));
    }
}
