package eu.ciechanowiec.adocent.rule.wording;

import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Month cases after explicit Polish prepositions, without inferring an omitted grammatical relation.
 */
@UtilityClass
final class PolishDateGrammar {

    private static final Pattern GOVERNOR = Pattern.compile("(?iU)\\b(w|we|od|do|przed|na)\\s+$");

    private static final Pattern LOCATIVE = Pattern.compile(
        "styczniu|lutym|marcu|kwietniu|maju|czerwcu|lipcu|sierpniu|wrześniu|październiku|listopadzie|grudniu"
    );

    private static final Pattern GENITIVE = Pattern.compile(
        "stycznia|lutego|marca|kwietnia|maja|czerwca|lipca|sierpnia|września|października|listopada|grudnia"
    );

    private static final Pattern INSTRUMENTAL = Pattern.compile(
        "styczniem|lutym|marcem|kwietniem|majem|czerwcem|lipcem|sierpniem|wrześniem|październikiem|listopadem|grudniem"
    );

    private static final Pattern ACCUSATIVE = Pattern.compile(
        "styczeń|luty|marzec|kwiecień|maj|czerwiec|lipiec|sierpień|wrzesień|październik|listopad|grudzień"
    );

    private static final Map<String, Pattern> CASES = Map.of(
        "w", LOCATIVE, "we", LOCATIVE, "na", LOCATIVE, "od", GENITIVE, "do", GENITIVE, "przed", INSTRUMENTAL
    );

    /**
     * Checks a directly governing preposition only for a month-and-year expression.
     *
     * @param wording the surrounding authored text
     * @param date    the recognized date
     * @return whether the explicit relation, if present, has the required month case
     */
    static boolean accepts(CharSequence wording, MatchResult date) {
        Matcher governor = GOVERNOR.matcher(wording.subSequence(0, date.start()));
        return Character.isDigit(date.group().charAt(0)) || !governor.find()
            || governed(governor.group(1), date.group().split("\\s+", 2)[0]);
    }

    private static boolean governed(String governor, String month) {
        Pattern required = CASES.getOrDefault(governor.toLowerCase(Locale.ROOT), INSTRUMENTAL);
        boolean directional = required != GENITIVE && ACCUSATIVE.matcher(month).matches();
        return required.matcher(month).matches() || directional;
    }
}
