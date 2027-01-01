package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngine;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.languagetool.AnalyzedSentence;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.Rule;

/**
 * A date from the previous year stays correct after a new year begins.
 *
 * <p>LanguageTool takes the day for one in January 2014 whenever JUnit is on the stack of the thread
 * that checks, so the dates of 2013 are those of the previous year whatever the real date is. A
 * document of one paragraph without a section is checked on the thread of the test, which keeps
 * JUnit on that stack.
 */
class PreviousYearDateTest {

    private static final String NEW_YEAR = "DATE_NEW_YEAR";

    private static final String WEEKDAY = "EN_DATE_WEEKDAY_CURRENTYEAR";

    @ParameterizedTest
    @MethodSource("dates")
    void acceptsADateFromThePreviousYearInJanuary(String identifier, String prose, @TempDir Path workspace) {
        assertEquals(0, new EnglishFindings(workspace, RuleId.of("LanguageTool", identifier)).count(prose));
    }

    /*
     * Without this check, a LanguageTool release that stops simulating January 2014 would leave the
     * test above passing for the wrong reason.
     */
    @ParameterizedTest
    @MethodSource("dates")
    @SneakyThrows
    void readsTheDateInTheSimulatedJanuary(String identifier, String prose) {
        JLanguageTool engine = LanguageToolEngine.startedFor(Language.ENGLISH);
        AnalyzedSentence sentence = engine.getAnalyzedSentence(prose);
        assertEquals(
            1,
            engine.getAllRules().stream()
                .filter(rule -> identifier.equals(rule.getId()))
                .mapToInt(rule -> matches(rule, sentence))
                .sum()
        );
    }

    /*
     * 7 October was a Monday in 2013 and a Tuesday in 2014.
     */
    private static Stream<Arguments> dates() {
        return Stream.of(
            Arguments.of(NEW_YEAR, "The parties signed the contract on 7 October 2013."),
            Arguments.of(NEW_YEAR, "The parties signed the contract on October 7, 2013."),
            Arguments.of(NEW_YEAR, "The parties signed the contract on 31/10/2013."),
            Arguments.of(NEW_YEAR, "The parties signed the contract on 10/31/2013."),
            Arguments.of(NEW_YEAR, "The parties signed the contract on 2013-10-31."),
            Arguments.of(WEEKDAY, "The parties signed the contract on Monday, 7 October."),
            Arguments.of(WEEKDAY, "The parties signed the contract on Monday, October 7.")
        );
    }

    @SneakyThrows
    private static int matches(Rule rule, AnalyzedSentence sentence) {
        return rule.match(sentence).length;
    }
}
