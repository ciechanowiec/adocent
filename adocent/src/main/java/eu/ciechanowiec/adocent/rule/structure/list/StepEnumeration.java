package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.lexicon.NounTag;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Bounded action-and-object predicates that enumerate steps rather than locate an action in time.
 *
 * <p>Each predicate is a telic action, so steps after it describe the means rather than a duration.
 * The object must be a dictionary-established noun phrase without prepositions, or one code span.
 * A second clause, an unknown object or another temporal head supplies no evidence. This keeps an
 * earlier completed action from turning a later wait through steps into an enumeration.
 *
 * @param language   the dictionary used for actions, objects and steps
 * @param vocabulary protected names that cannot establish a predicate
 */
record StepEnumeration(Language language, Vocabulary vocabulary) {

    private static final Pattern WORD = Pattern.compile("(?<![\\p{L}\\p{M}\\p{N}_])([\\p{L}\\p{M}]+)\\s+");

    private static final Set<String> ENGLISH = Set.of(
        "complete", "accept", "perform", "issue", "create", "register", "configure", "install", "publish"
    );

    private static final Set<String> POLISH = Set.of(
        "kończyć", "skończyć", "zakończyć", "przyjmować", "przyjąć", "wykonywać", "wykonać", "wydawać", "wydać",
        "tworzyć", "utworzyć", "rejestrować", "zarejestrować", "konfigurować", "skonfigurować", "instalować",
        "zainstalować", "publikować", "opublikować"
    );

    /**
     * Recognizes a supported action and object immediately before the introduction of steps.
     *
     * @param sentence aligned original and protected wording
     * @param end      the opening offset of the forward-pointing phrase
     * @param head     the noun after that phrase
     * @return whether the prefix establishes an enumeration of steps
     */
    boolean matches(IntroductionWording sentence, int end, String head) {
        String nounTag = new NounTag(this.language()).prefix();
        String lemma = this.language() == Language.ENGLISH ? "step" : "krok";
        String preposition = this.language() == Language.ENGLISH ? "through" : "w";
        return new WordReadings(this.language()).reads(head, nounTag, lemma)
            && Pattern.compile("(?iu)\\s+" + preposition + "\\s+$")
                .matcher(sentence.raw().substring(0, end)).results()
                .filter(match -> sentence.visible(match.start(), end))
                .anyMatch(match -> this.action(sentence, match.start()));
    }

    private boolean action(IntroductionWording sentence, int end) {
        return WORD.matcher(sentence.raw().substring(0, end)).results()
            .filter(match -> this.predicate(match.group(1)))
            .filter(match -> sentence.visible(match.start(), match.end(1)))
            .filter(match -> this.vocabulary().outsideName(sentence.raw(), match.start(), match.end(1)))
            .anyMatch(match -> this.object(sentence, match, end));
    }

    private boolean predicate(String word) {
        String tag = this.language() == Language.ENGLISH ? "VB" : "verb:";
        Set<String> predicates = this.language() == Language.ENGLISH ? ENGLISH : POLISH;
        return new WordReadings(this.language()).of(word).stream()
            .filter(reading -> WordReadings.tagged(reading, tag))
            .map(WordReadings::lemma).anyMatch(predicates::contains);
    }

    private boolean object(IntroductionWording sentence, MatchResult action, int end) {
        String raw = sentence.raw().substring(action.end(), end).strip();
        String live = sentence.live().substring(action.end(), end).strip();
        boolean literal = live.isEmpty() && raw.matches("`[^`\\r\\n]+`");
        boolean nominal = this.nominal(live) && Arrays.stream(live.split("\\s+")).noneMatch(this::preposition);
        return literal || nominal;
    }

    private boolean nominal(String text) {
        boolean verbalNoun = this.language() == Language.POLISH && text.matches("[\\p{L}\\p{M}]+")
            && new WordReadings(this.language()).of(text).stream()
                .anyMatch(reading -> WordReadings.tagged(reading, "ger:"));
        return verbalNoun || new ClauseShape(this.language()).nominal(text);
    }

    private boolean preposition(String word) {
        List<String> tags = this.language() == Language.ENGLISH ? List.of("IN", "TO") : List.of("prep:");
        return new WordReadings(this.language()).of(word).stream()
            .anyMatch(reading -> tags.stream().anyMatch(tag -> WordReadings.tagged(reading, tag)));
    }
}
