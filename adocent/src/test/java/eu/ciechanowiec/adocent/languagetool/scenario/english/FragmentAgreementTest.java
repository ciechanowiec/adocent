package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Subject agreement applies to standing sentences rather than fragments with an implied subject.
 */
class FragmentAgreementTest {

    private static final RuleId AGREEMENT = RuleId.of("LanguageTool", "AGREEMENT_SENT_START");

    private static final String FRAGMENT
        = "stores records automatically for a local archive, such as the town register";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[cols=\"1,3\"]\n|===\n|archive |%s\n|===",
            "[cols=\"1,3a\"]\n|===\n|archive |%s\n|===",
            ". %s",
            "== %s",
            ".%s\n[source,text]\n----\nexample\n----",
            "An [[operation,%s]]anchor names this operation.\n\nSee xref:#operation[]."
        }
    )
    void doesNotDemandAnIndependentSubjectFromAFragment(String source, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, AGREEMENT).count(source.formatted(FRAGMENT)));
    }

    @Test
    void retainsTheFindingWhenTheSameWordsStandAsAParagraph(@TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, AGREEMENT).count(FRAGMENT));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The dogs runs fast.",
            ". The dogs runs fast.",
            ". The archive keeps a record.\n+\nThe dogs runs fast."
        }
    )
    void retainsRealAgreementErrorsInStandingSentences(String source, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, AGREEMENT).count(source));
    }

    @Test
    void retainsSpellingErrorsInsideATableFragment(@TempDir Path root) {
        RuleId spelling = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");
        assertEquals(
            1,
            new EnglishFindings(root, spelling).count(
                "[cols=\"1,3\"]\n|===\n|archive |stores initializaton records\n|==="
            )
        );
    }

    @Test
    void retainsRepeatedArticlesInsideATableFragment(@TempDir Path root) {
        RuleId repetition = RuleId.of("LanguageTool", "DT_DT");
        assertEquals(
            1, new EnglishFindings(root, repetition).count(
                "[cols=\"1,3\"]\n|===\n|archive |stores the the records\n|==="
            )
        );
    }
}
