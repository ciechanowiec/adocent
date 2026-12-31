package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Objects opening with {@code no outside} and genuine typos at the upstream {@code NOW} boundary.
 */
class OutsideObjectTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "NOW");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The application reaches no outside service.",
            "The job writes no outside file.",
            "The application reaches no outside services.",
            "The application reached no outside service.",
            "The application has reached no outside service.",
            "The application is reaching no outside service.",
            "The application can reach no outside service.",
            "The application reads and writes no outside file.",
            "The script calls no outside program and stops.",
            "The board took no outside advice.",
            "We use no outside data.",
            "The plugin loads no outside class.",
            "The league admits no outside schools."
        }
    )
    void acceptsAnOutsideNounAsTheObjectOfAVerb(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The feature is no outside scope.",
            "The services live no outside production.",
            "The request went no outside production.",
            "The team is working no outside production.",
            "The job was moved no outside production.",
            "The files are now kept no outside production."
        }
    )
    void retainsTheFindingAfterAVerbWithoutAnObject(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "There no outside service exists.",
            "Their visits no outside town are rare.",
            "The company operates no outside Warsaw.",
            "The application reaches no in the network.",
            "The application reaches no a service."
        }
    )
    void retainsTheFindingOutsideTheObjectPhrase(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "We are no outside town.",
            "He moved no outside town.",
            "The office sits no outside town.",
            "The class meets no outside school.",
            "The shops no outside town are closed."
        }
    )
    void retainsTheFindingBeforeAPlaceWithoutAnArticle(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
