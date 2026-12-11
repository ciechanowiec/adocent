package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * One dictionary reading with the features used in Polish nominal agreement.
 *
 * <p>Each reading retains its own feature combination. Agreement requires a feature value shared
 * by every word, so pairwise intersections cannot invent a case shared by no complete phrase.
 *
 * @param kind    the part of speech
 * @param numbers the grammatical numbers
 * @param cases   the grammatical cases
 * @param genders the grammatical genders
 */
record PolishForm(String kind, Set<String> numbers, Set<String> cases, Set<String> genders) {

    private static final Set<String> NOUNS = Set.of("subst", "ger", "depr");

    private static final Set<String> MODIFIERS = Set.of("adj", "pact", "ppas");

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern VALUES = Pattern.compile("\\.");

    private static final int CASE = 2;

    private static final int GENDER = 3;

    /**
     * Keeps the reading immutable.
     */
    PolishForm {
        numbers = Set.copyOf(numbers);
        cases = Set.copyOf(cases);
        genders = Set.copyOf(genders);
    }

    /**
     * Reads nominal forms without relying on the engine's contextual choice of a homograph.
     *
     * @param word the written word
     * @return the dictionary's noun and modifier readings
     */
    static List<PolishForm> of(String word) {
        return new WordReadings(Language.POLISH).of(word).stream().flatMap(token -> form(token).stream())
            .filter(form -> form.noun() || form.modifier()).toList();
    }

    /**
     * Retains only the nominal readings that remain in the analyzed sentence.
     *
     * @param word the contextual token whose readings must not be broadened
     * @return the noun and modifier forms retained by the engine
     */
    static List<PolishForm> analyzed(AnalyzedTokenReadings word) {
        return word.getReadings().stream().flatMap(token -> form(token).stream())
            .filter(form -> form.noun() || form.modifier()).toList();
    }

    private static Optional<PolishForm> form(AnalyzedToken token) {
        return Optional.ofNullable(token.getPOSTag()).map(tag -> FIELDS.splitAsStream(tag).toList())
            .filter(fields -> fields.size() > GENDER)
            .map(
                fields -> new PolishForm(
                    fields.getFirst(), values(fields.get(1)), values(fields.get(CASE)), values(fields.get(GENDER))
                )
            );
    }

    private static Set<String> values(String field) {
        return VALUES.splitAsStream(field).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Identifies a noun or verbal noun.
     *
     * @return whether the reading is nominal
     */
    boolean noun() {
        return NOUNS.contains(this.kind());
    }

    /**
     * Identifies an adjective or participle.
     *
     * @return whether the reading can modify a noun
     */
    boolean modifier() {
        return MODIFIERS.contains(this.kind());
    }

    /**
     * Checks agreement across one complete selection of readings.
     *
     * @param readings the readings of the words, in phrase order
     * @return whether all readings share number, case and gender
     */
    static boolean agree(PolishForm... readings) {
        List<PolishForm> forms = List.of(readings);
        return !forms.isEmpty() && consistent(forms);
    }

    private static boolean consistent(List<PolishForm> forms) {
        return shared(forms, PolishForm::numbers) && shared(forms, PolishForm::cases)
            && shared(forms, PolishForm::genders);
    }

    private static boolean shared(List<PolishForm> forms, Function<PolishForm, Set<String>> feature) {
        return feature.apply(forms.getFirst()).stream()
            .anyMatch(value -> forms.stream().allMatch(form -> feature.apply(form).contains(value)));
    }
}
