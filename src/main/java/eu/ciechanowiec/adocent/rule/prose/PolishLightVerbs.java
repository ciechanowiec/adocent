package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.rule.wording.WordedSentence;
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
 * <p>Mieć miejsce buries występować only in the form miejsce. Nie ma miejsca says that there is no
 * room, miejsce na names what the room is for, and miejsce before a noun in the genitive, as in ma
 * miejsce zamieszkania, names a kind of place, so none of them is reported. The phrase is read also
 * in a sentence holding a link, a monospaced span or a quotation, as long as the author wrote both of
 * its words. The other pairs are read only in a sentence without such passages.
 *
 * @param worded the sentence to read, with the wording its author wrote in it
 */
record PolishLightVerbs(WordedSentence worded) {

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern BETWEEN = Pattern.compile("\\s+");

    private static final Pattern GENITIVE = Pattern.compile("[:.]gen\\b");

    private static final Set<String> MAKE = Set.of("dokonać", "dokonywać");

    private static final Set<String> CONDUCT = Set.of("przeprowadzić", "przeprowadzać");

    private static final Set<String> TAKE = Set.of("podjąć", "podejmować");

    private static final Set<String> PERFORM = Set.of("wykonać", "wykonywać");

    private static final Set<String> HAVE = Set.of("mieć");

    private static final String PLACE = "miejsce";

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

    private static final Map<String, String> HAD = Map.of(PLACE, "występować");

    private static final Map<Set<String>, Map<String, String>> PAIRS = Map.of(
        MAKE, MADE, CONDUCT, CONDUCTED, TAKE, TAKEN, PERFORM, PERFORMED, HAVE, HAD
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
            .filter(index -> this.written(words.get(index), words.get(index + 1)))
            .filter(index -> index + 2 >= words.size() || !adjective(words.get(index + 2).group()))
            .filter(index -> !room(words, index + 1))
            .mapToObj(index -> this.buried(words.get(index), words.get(index + 1)))
            .flatMap(Optional::stream);
    }

    private AuthoredSentence sentence() {
        return this.worded().sentence();
    }

    private boolean adjacent(MatchResult verb, MatchResult noun) {
        return BETWEEN.matcher(this.sentence().text().substring(verb.end(), noun.start())).matches();
    }

    private boolean written(MatchResult verb, MatchResult noun) {
        return this.sentence().text().substring(verb.start(), noun.end()).equals(
            this.worded().wording().substring(verb.start(), noun.end())
        );
    }

    private Optional<Finding> buried(MatchResult verb, MatchResult noun) {
        return direct(this.worded().authored() ? PAIRS : Map.of(HAVE, HAD), verb.group(), noun.group()).map(
            direct -> this.sentence().found(
                noun.start(), noun.end(),
                "'%s %s' expresses an action; use '%s' directly while keeping the rest of the sentence".formatted(
                    verb.group(), noun.group(), direct
                )
            )
        );
    }

    private static Optional<String> direct(Map<Set<String>, Map<String, String>> pairs, String verb, String noun) {
        return pairs.entrySet().stream()
            .filter(
                pair -> READINGS.of(verb).stream().anyMatch(
                    reading -> WordReadings.tagged(reading, "verb") && pair.getKey().contains(
                        WordReadings.lemma(reading)
                    )
                )
            ).flatMap(
                pair -> READINGS.of(noun).stream()
                    .filter(reading -> WordReadings.tagged(reading, "subst"))
                    .map(reading -> pair.getValue().get(WordReadings.lemma(reading)))
                    .flatMap(Stream::ofNullable)
            ).findFirst();
    }

    private static boolean room(List<MatchResult> words, int noun) {
        String written = words.get(noun).group();
        boolean place = READINGS.of(written).stream().anyMatch(reading -> PLACE.equals(WordReadings.lemma(reading)));
        boolean named = noun + 1 < words.size() && named(words.get(noun + 1).group());
        return place && (!PLACE.equalsIgnoreCase(written) || named);
    }

    /*
     * Miejsce na names what the room is for, and a noun in the genitive, as in miejsce zamieszkania,
     * names the kind of place.
     */
    private static boolean named(String next) {
        return "na".equalsIgnoreCase(next) || READINGS.of(next).stream().anyMatch(
            reading -> WordReadings.tagged(reading, "subst") && GENITIVE.matcher(
                Optional.ofNullable(reading.getPOSTag()).orElse("")
            ).find()
        );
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
