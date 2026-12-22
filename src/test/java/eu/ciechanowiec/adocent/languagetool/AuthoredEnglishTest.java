package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.markup.AnnotatedTextBuilder;
import org.languagetool.rules.Rule;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.SuggestedReplacement;

/**
 * The matches and the suggestions of the English the engine library registers, reached without
 * writing out the suggestions nobody reads.
 */
class AuthoredEnglishTest {

    private static final String SENTENCE = "Every word of the sentence is written correctly.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            SENTENCE,
            "The recieved mesage was seperate from teh orginal one.",
            "He dont know wether its raining, however he go outside.",
            "This is is an an example of a example , with a mispelled word .",
            "The qwzx vbnm asdf jklp names are unknown.",
            "She could of went their yesterday , and and she did'nt.",
            "the the colour colour of grammes and kilogrammes",
            "I am agree with you're proposal because of it's usefull."
        }
    )
    void raisesTheMatchesOfTheRegisteredLanguage(String sentence) {
        assertEquals(
            read(new JLanguageTool(Languages.getLanguageForShortCode("en-US")), sentence),
            read(started(), sentence)
        );
    }

    @Test
    void raisesSeveralMatchesToCompare() {
        assertFalse(read(started(), "The recieved mesage was seperate.").isEmpty());
    }

    @Test
    void writesOutTheSuggestionsOfAMatchOnlyWhenTheyAreRead() {
        AtomicInteger written = new AtomicInteger();
        List<RuleMatch> kept = filtered(written, 20);
        assertEquals(0, written.get());
        assertEquals(
            List.of("word", "word"), kept.stream().map(match -> match.getSuggestedReplacements().getFirst()).toList()
        );
        assertEquals(2, written.get());
    }

    @Test
    void keepsOneOfTwoMatchesOverTheSameWords() {
        assertEquals(1, filtered(new AtomicInteger(), 2).size());
    }

    /*
     * Two matches of five characters each, one at the start of a sentence and one at the given place,
     * taken through both steps the engine takes after its rules.
     */
    @SneakyThrows
    private static List<RuleMatch> filtered(AtomicInteger written, int second) {
        Rule rule = started().getAllRules().getFirst();
        List<RuleMatch> matches = List.of(match(rule, 0, written), match(rule, second, written));
        try (AuthoredEnglish english = new AuthoredEnglish()) {
            return english.filterRuleMatchesAfterOverlapping(
                english.filterRuleMatches(matches, new AnnotatedTextBuilder().addText(SENTENCE).build(), Set.of())
            );
        }
    }

    private static RuleMatch match(Rule rule, int from, AtomicInteger written) {
        RuleMatch match = new RuleMatch(rule, null, from, from + 5, "A message.");
        match.setOriginalErrorStr(SENTENCE.substring(from, from + 5));
        match.setLazySuggestedReplacements(
            () -> {
                written.incrementAndGet();
                return List.of(new SuggestedReplacement("word"));
            }
        );
        return match;
    }

    private static JLanguageTool started() {
        JLanguageTool engine = new JLanguageTool(new AuthoredEnglish());
        engine.setCleanOverlappingMatches(false);
        return engine;
    }

    @SneakyThrows
    private static List<String> read(JLanguageTool engine, String sentence) {
        return engine.check(sentence).stream().map(
            match -> "%s %d-%d %s %s".formatted(
                match.getRule().getId(), match.getFromPos(), match.getToPos(), match.getMessage(),
                match.getSuggestedReplacements()
            )
        ).toList();
    }
}
