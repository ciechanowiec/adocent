package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Articles determining objects in relational phrases and unnecessary classification articles.
 */
class ClassificationObjectTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "KIND_OF_A");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Primary type of an index definition node.",
            "Primary type of an access control list.",
            "The mechanism reads the resource type of a resource.",
            "The type of a resource determines its behavior.",
            "The returned type of an expression is stored.",
            "Type of an object.",
            "The mechanism reads its type of a resource.",
            "* primary type of an index definition node",
            "The mechanism reads the resource type of an xref:#object[object]."
        }
    )
    void preservesArticlesDeterminingTheObject(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "What kind of a man is Bush?",
            "Do you have any kind of an alibi?",
            "What type of a resource is this?",
            "What primary type of an index is this?",
            "Any primary type of an index is accepted.",
            "This is a type of a resource.",
            "This is a different type of a resource.",
            "What sort of an animal is this?"
        }
    )
    void retainsUnnecessaryArticlesInClassificationPhrases(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
