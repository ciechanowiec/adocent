package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A web address LanguageTool keeps as one token stops no sentence from being checked.
 *
 * <p>The Polish rhyme rule compiles the ending of a token it matched as a regular expression, and
 * an address holding a bracket or a parenthesis does not compile. The English documents carry the
 * same addresses, so the two languages are shown to read them alike.
 */
class LiteralTokensTest {

    private static final Set<String> POLISH = Set.of("MORFOLOGIK_RULE_PL_PL");

    private static final Set<String> ENGLISH = Set.of("MORFOLOGIK_RULE_EN_US");

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/literal-tokens/failing.csv", numLinesToSkip = 1)
    void checksTheRestOfASentenceHoldingAnAddressWithBrackets(
        Language language, String body, String rule, String rejected
    ) {
        this.check().assertSingleAt(language, body, rule, rejected);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/literal-tokens/passing.csv", numLinesToSkip = 1)
    void raisesNothingAboutACorrectSentenceHoldingAnAddressWithBrackets(Language language, String body) {
        assertEquals(List.of(), this.check().findings(language, body), body);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Zobacz https://example.org/Odra_(odra) (teraz)?|Zobacz https://example.org/Odra__odra) (teraz)?",
            "ENGLISH|See https://example.org/Flu_(flu) (now)?|See https://example.org/Flu__flu) (now)?",
            "POLISH|Wpis https://example.org/faq/[Co i a+b*c|Wpis https://example.org/faq/_Co i a+b*c",
            "ENGLISH|Entry https://example.org/faq/[What and a+b*c|Entry https://example.org/faq/_What and a+b*c"
        }
    )
    void makesLiteralOnlyTheSyntaxOfTokensLongerThanOneCharacter(Language language, String text, String shown) {
        assertEquals(shown, new LiteralTokens(text).shown(LanguageToolEngine.startedFor(language)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Zobacz https://example.org/Odra_(odra) teraz.|Zobacz https://example.org/Odra_(odra)",
            "See https://example.org/Flu_(flu) now.|See https://example.org/Flu_(flu)",
            "Zobacz https://example.org/Odra_(odra).|Zobacz https://example.org/Odra_(odra).~",
            "See https://example.org/Flu_(flu).|See https://example.org/Flu_(flu).~"
        }
    )
    void handsOverTheSentenceAsWrittenWhenItsTokensDoNotAddUpToIt(String text, String joined) {
        List<String> tokens = List.of(joined.split("(?<= )|(?= )"));
        assertEquals(text, new LiteralTokens(text).shown(tokens));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Zobacz https://example.org/Odra_(odra) teraz.|Zobacz https://example.org/Odra__odra_ teraz.",
            "See https://example.org/Flu_(flu) now.|See https://example.org/Flu__flu_ now."
        }
    )
    void replacesTheSyntaxOfTokensThatAddUpToTheSentence(String text, String shown) {
        List<String> tokens = List.of(text.split("(?<= )|(?= )"));
        assertEquals(shown, new LiteralTokens(text).shown(tokens));
    }

    private RuleSetCheck check() {
        return new RuleSetCheck(this.root, "Address", POLISH, ENGLISH);
    }
}
