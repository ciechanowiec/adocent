package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;

/**
 * A Polish light verb followed directly by the noun that names its action.
 *
 * <p>Polish buries a verb in a phrase such as dokonać analizy or podjąć decyzję, where a light verb
 * carries no action of its own and the noun after it names the action a direct verb states. The
 * dictionary establishes both words: the first must read as a form of the light verb and the second
 * as a noun whose action the light verb is paired with. A noun followed by an adjective, as in
 * analizę statystyczną, carries a modifier the direct verb would lose, so it is left alone.
 *
 * @param sentence the sentence to read
 */
record PolishLightVerbs(AuthoredSentence sentence) {

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern BETWEEN = Pattern.compile("\\s+");

    private static final Set<String> MAKE = Set.of("dokonać", "dokonywać");

    private static final Set<String> CONDUCT = Set.of("przeprowadzić", "przeprowadzać");

    private static final Set<String> TAKE = Set.of("podjąć", "podejmować");

    private static final Set<String> PERFORM = Set.of("wykonać", "wykonywać");

    private static final Map<String, String> MADE = Map.ofEntries(
        Map.entry("analiza", "przeanalizować"), Map.entry("ocena", "ocenić"), Map.entry("zmiana", "zmienić"),
        Map.entry("weryfikacja", "zweryfikować"), Map.entry("modyfikacja", "zmodyfikować"),
        Map.entry("aktualizacja", "zaktualizować"), Map.entry("wybór", "wybrać"), Map.entry("zakup", "kupić"),
        Map.entry("płatność", "zapłacić"), Map.entry("wpłata", "wpłacić"), Map.entry("korekta", "poprawić"),
        Map.entry("sprawdzenie", "sprawdzić"), Map.entry("instalacja", "zainstalować")
    );

    private static final Map<String, String> CONDUCTED = Map.of(
        "analiza", "przeanalizować", "ocena", "ocenić", "weryfikacja", "zweryfikować", "badanie", "zbadać",
        "kontrola", "skontrolować", "test", "przetestować", "instalacja", "zainstalować"
    );

    private static final Map<String, String> TAKEN = Map.of("decyzja", "zdecydować", "próba", "spróbować");

    private static final Map<String, String> PERFORMED = Map.of(
        "analiza", "przeanalizować", "weryfikacja", "zweryfikować", "aktualizacja", "zaktualizować",
        "instalacja", "zainstalować", "konfiguracja", "skonfigurować", "sprawdzenie", "sprawdzić"
    );

    private static final Map<Set<String>, Map<String, String>> PAIRS = Map.of(
        MAKE, MADE, CONDUCT, CONDUCTED, TAKE, TAKEN, PERFORM, PERFORMED
    );

    /**
     * Finds each buried verb of the sentence.
     *
     * @return one finding at each noun that names the action of a light verb before it
     */
    Stream<Finding> found() {
        List<MatchResult> words = WORD.matcher(this.sentence().text()).results().toList();
        return IntStream.range(0, words.size() - 1)
            .filter(index -> this.adjacent(words.get(index), words.get(index + 1)))
            .filter(index -> index + 2 >= words.size() || !adjective(words.get(index + 2).group()))
            .mapToObj(index -> this.buried(words.get(index), words.get(index + 1)))
            .flatMap(Optional::stream);
    }

    private boolean adjacent(MatchResult verb, MatchResult noun) {
        return BETWEEN.matcher(this.sentence().text().substring(verb.end(), noun.start())).matches();
    }

    private Optional<Finding> buried(MatchResult verb, MatchResult noun) {
        return direct(verb.group(), noun.group()).map(
            direct -> this.sentence().found(
                noun.start(), noun.end(),
                "'%s %s' expresses an action; use '%s' directly while keeping the rest of the sentence".formatted(
                    verb.group(), noun.group(), direct
                )
            )
        );
    }

    private static Optional<String> direct(String verb, String noun) {
        return PAIRS.entrySet().stream()
            .filter(
                pair -> READINGS.of(verb).stream().anyMatch(
                    reading -> WordReadings.tagged(reading, "verb") && pair.getKey().contains(
                        WordReadings.lemma(reading)
                    )
                )
            )
            .flatMap(
                pair -> READINGS.of(noun).stream()
                    .filter(reading -> WordReadings.tagged(reading, "subst"))
                    .map(reading -> pair.getValue().get(WordReadings.lemma(reading)))
                    .flatMap(Stream::ofNullable)
            )
            .findFirst();
    }

    /*
     * A word read as an adjective and never as a noun modifies the noun before it. A word that also
     * reads as a noun, such as danych, may be the object of the action instead.
     */
    private static boolean adjective(String word) {
        List<AnalyzedToken> readings = READINGS.of(word);
        return readings.stream().anyMatch(reading -> WordReadings.tagged(reading, "adj"))
            && readings.stream().noneMatch(reading -> WordReadings.tagged(reading, "subst"));
    }
}
