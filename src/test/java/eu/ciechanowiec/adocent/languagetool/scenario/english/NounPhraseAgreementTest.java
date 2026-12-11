package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The agreement rules that read a word inside a determined noun phrase as the verb of the word
 * before it. Technical prose stacks nouns into such a phrase, and the sentence states its predicate
 * on one side of the phrase or the other, so one reading of the phrase answers all of them. The
 * readings that keep a match are read at the {@code HE_VERB_AGR} boundary they were written for, and
 * one of them is read again here to show that widening the rules the reading serves turns none of
 * them off.
 */
class NounPhraseAgreementTest {

    private static final RuleId SINGULAR
        = RuleId.of("LanguageTool", "PCT_SINGULAR_NOUN_PLURAL_VERB_AGREEMENT");

    private static final RuleId NAME = RuleId.of("LanguageTool", "HE_VERB_AGR");

    @Test
    void omitsANounStackThePredicateOfTheSentenceStandsBefore(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, SINGULAR).count(
                "It is written for the team: the solution architect, the delivery lead, and the editor."
            )
        );
    }

    @Test
    void omitsANounStackWrittenAmongCoordinatedNounPhrases(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, SINGULAR).count(
                "Optimization covers readable URLs, semantic markup, a stable link structure, and the"
                    + " redirect mechanism."
            )
        );
    }

    @Test
    void omitsANounStackStandingAsTheObjectOfItsSentence(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, NAME).count(
                "The alternative holds the completed WordPress build until the combined launch."
            )
        );
    }

    @Test
    void retainsAHeadNoDeterminerIntroducesUnderTheWidenedRules(@TempDir Path workspace) {
        assertEquals(
            1,
            new EnglishFindings(workspace, NAME).count(
                "Test Page capture on 2026-08-18 measured 3.4 MB for the home pages."
            )
        );
    }
}
