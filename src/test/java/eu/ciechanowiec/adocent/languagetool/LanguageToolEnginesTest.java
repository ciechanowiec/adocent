package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.Rule;
import org.languagetool.rules.RuleMatch;

/**
 * An engine lent out is lent again once handed back, a thread asking while one is lent is lent
 * another, none of them is the engine the run reads with on its own thread, every one of them
 * reads with every rule on, the engine warmed ahead of a reading is the one lent next, and an
 * engine told a spelling skips that spelling as written and objects to it written in another case.
 */
class LanguageToolEnginesTest {

    private static final String TOLD = "Zzzxqq";

    private static final String SPELLING = "MORFOLOGIK_RULE_EN_US";

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsTheSameEngineAgainOnceItIsHandedBack(Language language) {
        LanguageToolEngines engines = new LanguageToolEngines();
        assertSame(engines.with(language, engine -> engine), engines.with(language, engine -> engine));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsAnotherEngineWhileOneIsLent(Language language) {
        LanguageToolEngines engines = new LanguageToolEngines();
        List<JLanguageTool> both = engines.with(
            language, outer -> engines.with(language, inner -> List.of(outer, inner))
        );
        assertNotSame(both.getFirst(), both.getLast());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsNoEngineTheRunReadsWithOnItsOwnThread(Language language) {
        assertNotSame(
            new LanguageToolEngine().startedFor(language),
            new LanguageToolEngines().with(language, engine -> engine)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsAnEngineWithEveryRuleOn(Language language) {
        assertEquals(
            active(new LanguageToolEngine().startedFor(language)),
            new LanguageToolEngines().with(language, LanguageToolEnginesTest::active)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsTheWarmedEngineNext(Language language) {
        LanguageToolEngines engines = new LanguageToolEngines();
        assertSame(engines.warmed(IgnoredSpellings.none(language)), engines.with(language, engine -> engine));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsTheEngineWarmedAheadNext(Language language) {
        LanguageToolEngines engines = new LanguageToolEngines();
        engines.warmingAhead(language);
        assertSame(engines.warmed(IgnoredSpellings.none(language)), engines.with(language, engine -> engine));
    }

    @Test
    void lendsAnEngineThatSkipsTheToldSpellingAndObjectsToItsLowercaseForm() {
        String prefix = "The %s report and the ".formatted(TOLD);
        List<Integer> objected = new LanguageToolEngines().with(
            new IgnoredSpellings(Language.ENGLISH, Set.of(TOLD)),
            engine -> misspelled(engine, prefix + TOLD.toLowerCase(Locale.ROOT) + " report arrived.")
        );
        assertEquals(List.of(prefix.length()), objected);
    }

    @SneakyThrows
    private static List<Integer> misspelled(JLanguageTool engine, String sentence) {
        return engine.check(sentence).stream()
            .filter(match -> SPELLING.equals(match.getRule().getId()))
            .map(RuleMatch::getFromPos)
            .toList();
    }

    private static Set<String> active(JLanguageTool engine) {
        return engine.getAllActiveRules().stream().map(Rule::getId).collect(Collectors.toUnmodifiableSet());
    }
}
