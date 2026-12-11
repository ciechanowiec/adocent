package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.lexicon.NounTag;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A closed family of English and Polish enumeration phrases, not a ban on individual words.
 *
 * @param language   the language of the introduction
 * @param vocabulary protected names declared by the document
 */
record ForwardIntroduction(Language language, Vocabulary vocabulary) {

    private static final String HOOK_PREFIX = "commit";

    private static final Pattern ENGLISH = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_])the\\s+following(?![\\p{L}\\p{M}\\p{N}_])",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern POLISH = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_])następując(?:y|a|e|ą|ego|ej|emu|ym|ymi|ych)"
            + "(?![\\p{L}\\p{M}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern WORD = Pattern.compile(
        "\\s+([\\p{L}\\p{M}]+|[0-9]+)(?![\\p{L}\\p{M}\\p{N}_])"
    );

    private static final Set<String> ENGLISH_HEADS = Set.of(
        "constraint", "condition", "rule", "case", "phase", "step", "example", "configuration",
        "procedure", "requirement", "paragraph", "item", "check"
    );

    private static final Set<String> POLISH_HEADS = Set.of(
        "ograniczenie", "warunek", "zasada", "reguła", "przypadek", "faza", "etap", "krok",
        "przykład", "konfiguracja", "procedura", "wymaganie", "akapit", "punkt", "element",
        "kontrola"
    );

    private static final Set<String> VERBAL_TAIL = Set.of(
        "out", "over", "aside", "away", "back", "down", "off", "up", "a", "an", "the"
    );

    private static final Set<String> TIME_HEADS = Set.of(
        "phase", "step", "procedure", "faza", "etap", "krok", "procedura"
    );

    private static final Set<String> TIME_VERBS = Set.of(
        "start", "begin", "end", "follow", "come", "last", "occur",
        "zaczynać", "zacząć", "rozpoczynać", "rozpocząć", "kończyć", "skończyć", "zakończyć",
        "następować", "nastąpić", "trwać"
    );

    private static final Pattern PREVIOUS_WORD = Pattern.compile("([\\p{L}\\p{M}]+)\\s+$");

    /**
     * Recognizes a supported, unprotected forward-reference phrase in the final sentence.
     *
     * @param sentence aligned source and author wording
     * @return whether a supported phrase is present
     */
    boolean matches(IntroductionWording sentence) {
        Pattern trigger = this.language() == Language.ENGLISH ? ENGLISH : POLISH;
        return trigger.matcher(sentence.raw()).results().anyMatch(
            match -> this.end(sentence, match).filter(
                end -> sentence.visible(match.start(), end)
                    && this.vocabulary().outsideName(sentence.raw(), match.start(), end)
            ).isPresent()
        );
    }

    private Optional<Integer> end(IntroductionWording sentence, MatchResult trigger) {
        String text = sentence.raw();
        return next(text, trigger.end()).flatMap(
            first -> this.cardinal(first.group(1)) ? next(text, first.end()) : Optional.of(first)
        ).flatMap(
            first -> this.additional(first.group(1)) ? next(text, first.end()) : Optional.of(first)
        ).flatMap(head -> this.headEnd(text, head).filter(_ -> !this.temporal(sentence, head, trigger)));
    }

    private boolean temporal(IntroductionWording sentence, MatchResult head, MatchResult trigger) {
        String text = sentence.raw();
        boolean period = new WordReadings(this.language()).of(head.group(1)).stream()
            .map(WordReadings::lemma).anyMatch(TIME_HEADS::contains);
        boolean prefix = PREVIOUS_WORD.matcher(text.substring(0, trigger.start())).results().findFirst()
            .map(word -> word.group(1)).filter(this::preposition).isPresent();
        boolean predicate = next(text, head.end()).map(word -> word.group(1)).filter(this::temporalVerb).isPresent();
        boolean enumerating = text.substring(head.end()).strip().matches("[.!?]")
            && this.enumerating(sentence, head, trigger);
        boolean temporalPrefix = prefix && !enumerating;
        boolean time = temporalPrefix || predicate;
        return period && time;
    }

    private boolean enumerating(IntroductionWording sentence, MatchResult head, MatchResult trigger) {
        return new EnumerationPrefix(this.language(), this.vocabulary()).matches(sentence, trigger.start())
            || new StepEnumeration(this.language(), this.vocabulary()).matches(
                sentence, trigger.start(), head.group(1)
            );
    }

    private boolean additional(String word) {
        return this.language() == Language.ENGLISH ? "additional".equalsIgnoreCase(word)
            : new WordReadings(this.language()).reads(word, "adj:", "dodatkowy");
    }

    private boolean temporalVerb(String word) {
        String prefix = this.language() == Language.ENGLISH ? "VB" : "verb:";
        return new WordReadings(this.language()).of(word).stream()
            .filter(reading -> WordReadings.tagged(reading, prefix))
            .map(WordReadings::lemma).anyMatch(TIME_VERBS::contains);
    }

    private boolean preposition(String word) {
        List<String> prefixes = this.language() == Language.ENGLISH ? List.of("IN", "TO") : List.of("prep:");
        return new WordReadings(this.language()).of(word).stream()
            .anyMatch(reading -> prefixes.stream().anyMatch(prefix -> WordReadings.tagged(reading, prefix)));
    }

    private Optional<Integer> headEnd(String text, MatchResult head) {
        if (this.language() == Language.ENGLISH && HOOK_PREFIX.equalsIgnoreCase(head.group(1))) {
            return next(text, head.end()).filter(word -> word.group(1).matches("(?i)hooks?"))
                .map(MatchResult::end);
        }
        return Optional.of(head).filter(word -> this.noun(word.group(1)))
            .filter(word -> !this.verbal(text, word)).map(MatchResult::end);
    }

    private boolean noun(String word) {
        Set<String> heads = this.language() == Language.ENGLISH ? ENGLISH_HEADS : POLISH_HEADS;
        String prefix = new NounTag(this.language()).prefix();
        return new WordReadings(this.language()).of(word).stream().filter(
            reading -> WordReadings.tagged(reading, prefix)
        ).map(WordReadings::lemma).anyMatch(heads::contains);
    }

    private boolean cardinal(String word) {
        String prefix = this.language() == Language.ENGLISH ? "CD" : "num:";
        return word.matches("[0-9]+") || new WordReadings(this.language()).of(word).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, prefix));
    }

    private boolean verbal(String text, MatchResult head) {
        return this.language() == Language.ENGLISH
            && new WordReadings(this.language()).of(head.group(1)).stream()
                .anyMatch(reading -> WordReadings.tagged(reading, "VB"))
            && next(text, head.end()).map(word -> word.group(1).toLowerCase(Locale.ROOT))
                .filter(VERBAL_TAIL::contains).isPresent();
    }

    private static Optional<MatchResult> next(String text, int from) {
        Matcher matcher = WORD.matcher(text).region(from, text.length());
        return matcher.lookingAt() ? Optional.of(matcher.toMatchResult()) : Optional.empty();
    }
}
