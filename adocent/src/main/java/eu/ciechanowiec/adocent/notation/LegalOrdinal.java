package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The numeric identity of the closed ordinal vocabulary used by statutory sentences and dashes.
 */
@UtilityClass
public final class LegalOrdinal {

    private static final JsonNode ORDINALS = new CarriedJson("polish-legal-notation").parsed().get("ordinals");

    private static final int TEN = 10;

    private static final int TWENTY = 20;

    private static final int HUNDRED = 100;

    private static final int FIRST_TENS = 2;

    private static final List<String> ONES = words("ones");

    private static final List<String> STANDALONE = words("standalone");

    private static final List<String> TENS = words("tens");

    private static final Map<String, Integer> NUMBERS = IntStream.rangeClosed(1, HUNDRED).boxed()
        .collect(Collectors.toUnmodifiableMap(LegalOrdinal::word, Function.identity()));

    /**
     * Reads a catalog ordinal independently of its grammatical role in the locator.
     *
     * @param word the ordinal wording
     * @return its one-based number, absent for wording outside the catalog
     */
    public static Optional<Integer> number(String word) {
        return Optional.ofNullable(NUMBERS.get(word));
    }

    /**
     * Names a counted dash in the catalog's ordinal notation.
     *
     * @param number the one-based position
     * @return the ordinal word, or the number when the vocabulary has no word for it
     */
    public static String word(int number) {
        if (number > 0 && number < TWENTY) {
            return underTwenty(number);
        }
        return larger(number);
    }

    private static String underTwenty(int number) {
        return number < TEN ? ONES.get(number - 1) : STANDALONE.get(number - TEN);
    }

    private static String larger(int number) {
        if (number == HUNDRED) {
            return STANDALONE.getLast();
        }
        return number >= TWENTY && number < HUNDRED ? compound(number) : Integer.toString(number);
    }

    private static String compound(int number) {
        String last = number % TEN == 0 ? "" : " " + ONES.get(number % TEN - 1);
        return TENS.get(number / TEN - FIRST_TENS) + last;
    }

    private static List<String> words(String group) {
        return ORDINALS.get(group).valueStream().map(JsonNode::asString).toList();
    }
}
