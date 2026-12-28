package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the concreteness rule reads an English sentence against the English cap.
 *
 * <p>Sentences built from abstract values and management vocabulary are reported. Contract clauses,
 * reports and instructions are not. A word that usually means something else in work documents than in
 * everyday talk is graded by its meaning there.
 */
class EnglishConcretenessTest {

    private static final int HALF = 50;

    @TempDir
    private Path root;

    @Test
    void objectsToTheExampleOfItsCatalogEntry() {
        String example = new RuleCatalog().rule(new RuleId("Readability", "ConcreteVocabulary")).orElseThrow()
            .guidance().failingExample();
        assertEquals(1, this.findings(example + "."), example);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Our values are integrity, honesty, responsibility, commitment and passion for excellence.",
            "The strategic priority is the optimization of processes and the maximization of value for stakeholders.",
            "Digital transformation unlocks synergies and drives sustainable value creation.",
            "Our strategic vision drives sustainable success and meaningful engagement."
        }
    )
    void objectsToASentenceBuiltFromAbstractWords(String sentence) {
        assertEquals(1, this.findings(sentence), sentence);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The final outcome differs from the interim outcome.",
            "The tenant returns the keys to the landlord on the last day of the lease.",
            "The server writes each request to a log file in the home directory of the user.",
            "The parties keep confidential information secret for five years after the agreement ends.",
            "A breach of this obligation entitles the other party to terminate the agreement without notice.",
            "The results show a relationship between the level of education and satisfaction with work."
        }
    )
    void acceptsLegalReportAndInstructionSentences(String sentence) {
        assertEquals(0, this.findings(sentence), sentence);
    }

    /*
     * The sentences differ in one abstract word, which brings the second one to seven graded words.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Honesty, integrity, commitment, responsibility and dignity matter.|0",
            "Honesty, integrity, commitment, responsibility, loyalty and dignity matter.|1"
        }
    )
    void judgesOnlyASentenceWithSevenGradedWords(String sentence, int expected) {
        assertEquals(expected, this.findings(sentence), sentence);
    }

    @ParameterizedTest
    @ValueSource(strings = {"key", "address", "framework", "roadmap"})
    void gradesAWordByItsMeaningInWorkDocuments(String word) {
        assertTrue(new Abstractness(word).grade().orElseThrow() > HALF, word);
    }

    @ParameterizedTest
    @CsvSource(
        {
            "invoices, invoice", "Contracts, contract", "rates, rate", "stages, stage", "codes, code",
            "processes, process", "matches, match", "keys, key", "policies, policy"
        }
    )
    void gradesAPluralByItsSingular(String plural, String singular) {
        assertEquals(new Abstractness(singular).grade(), new Abstractness(plural).grade(), plural);
    }

    @Test
    void leavesOutFunctionWordsAndTheFirstHalfOfAContraction() {
        assertEquals(List.of(), Abstractness.graded(List.of("However", "it", "cannot", "don", "t", "won", "t")));
    }

    private int findings(String sentence) {
        List<?> findings = new LanguageText(this.root, Language.ENGLISH).checked(rule(), sentence);
        return findings.size();
    }

    private static ConcreteVocabulary rule() {
        return new ConcreteVocabulary(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), Language.ENGLISH)
        );
    }
}
