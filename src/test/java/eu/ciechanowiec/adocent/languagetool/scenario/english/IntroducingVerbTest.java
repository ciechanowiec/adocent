package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Verbs ending a sentence before its colon and genuine plural nouns after an article at the upstream
 * {@code A_NNS} boundary.
 */
class IntroducingVerbTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "A_NNS");

    private static final String ITEMS = "\n... the number of visits,\n... the number of sign-ups.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A printed part shows:", "A highlighted part shows:", "An optional part shows:", "A typical final shows:",
            "A televised final shows:"
        }
    )
    void omitsTheVerbOfAnOpeningSubjectInANestedListIntroduction(String introduction, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, ". *First*\n.. " + introduction + ITEMS));
    }

    @Test
    void omitsTheVerbOfAnOpeningSubjectInAParagraphIntroducingAList(@TempDir Path workspace) {
        assertEquals(
            0, findings(workspace, "A printed part shows:\n\n* the number of visits,\n* the number of sign-ups.")
        );
    }

    @Test
    void omitsTheVerbAfterACrossReferenceToTheSubject(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "[[printed-part]]A _printed part_ is a part of a report.\n\n"
                    + ". *First*\n.. A xref:#printed-part[printed part] shows:" + ITEMS
                    + "\n. *Second*\n.. A xref:#printed-part[printed part] shows four kinds of content:" + ITEMS
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"We bought a tickets for the final.", "A results shows the winners."})
    void retainsAPluralNounInAContinuingSentence(String sentence, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, sentence));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Each report has a printed part shows:", "We need a printed part lists:"})
    void retainsAPluralNounAfterAnEarlierVerb(String introduction, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, ". *First*\n.. " + introduction + ITEMS));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"A printed part children:", "A simple wooden desks:", "A bright new lights:", "A results:"}
    )
    void retainsAPluralNounThatCannotBeTheVerbOfASingularNoun(String introduction, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, ". *First*\n.. " + introduction + ITEMS));
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
