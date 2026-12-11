package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A number and one lowercase letter that designates an inserted unit of text.
 *
 * <p>LanguageTool's {@code LICZEBNIKI} reads a number written with a letter after it as an ordinal
 * number given a case ending, and asks for the number with a period. Polish law designates an article
 * or a passage inserted after an existing one by its number and one letter, as in {@code Art. 32a.},
 * {@code 1a.} or {@code art. 32a ustawy}, and the suggested {@code 32.} would name a different
 * article. A designation is recognized by the period that closes it or by the unit it follows: the
 * abbreviations {@code art.} and {@code ust.}, {@code pkt}, {@code ppkt} and the sign {@code §}, in
 * either case. Other numbers the same unit governs may come between, as in {@code ust. 2 i 2a}. A
 * number with a case ending, as in {@code w 3-cim rozdziale}, and a number and letter that neither
 * closes with a period nor follows a unit stay reported.
 */
@UtilityClass
final class InsertedDesignation {

    private static final String RULE = "LICZEBNIKI";

    private static final Pattern DESIGNATION = Pattern.compile("\\d+[a-z]");

    private static final Pattern NUMBER = Pattern.compile("\\d+[a-z]?");

    private static final String PERIOD = ".";

    private static final Set<String> JOINING = Stream.concat(
        PolishLegalNotation.listJoins().stream(), Stream.of(",", "-")
    ).collect(Collectors.toUnmodifiableSet());

    private static final Set<String> CLOSED_UNITS = PolishLegalNotation.units().stream().map(LegalUnit::keyword)
        .filter(keyword -> keyword.endsWith(".")).map(keyword -> keyword.substring(0, keyword.length() - 1))
        .collect(Collectors.toUnmodifiableSet());

    private static final Set<String> BARE_UNITS = PolishLegalNotation.units().stream().map(LegalUnit::keyword)
        .filter(keyword -> !keyword.endsWith(".")).collect(Collectors.toUnmodifiableSet());

    /**
     * Keeps a match unless it marks a designation closed by a period or following a legal unit.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !designated(match);
    }

    private static boolean designated(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (marked.size() != 1 || !DESIGNATION.matcher(marked.getFirst().getToken()).matches()) {
            return false;
        }
        AnalyzedTokenReadings number = marked.getFirst();
        return closed(match, number) || afterUnit(MarkedTokens.before(match, number));
    }

    private static boolean closed(RuleMatch match, AnalyzedTokenReadings number) {
        return MarkedTokens.after(match, number).stream().findFirst()
            .filter(next -> PERIOD.equals(next.getToken()) && !next.isWhitespaceBefore())
            .isPresent();
    }

    /*
     * A unit may govern several numbers, as in "ust. 2 i 2a" or "ust. 1-2a", so the numbers before
     * the designation and the words and signs joining them are passed over until the unit is reached.
     */
    private static boolean afterUnit(List<AnalyzedTokenReadings> earlier) {
        int at = earlier.size() - 1;
        while (
            at > 0 && JOINING.contains(lower(earlier.get(at)))
                && NUMBER.matcher(earlier.get(at - 1).getToken()).matches()
        ) {
            at -= 2;
        }
        return at >= 0 && (BARE_UNITS.contains(lower(earlier.get(at))) || closedUnit(earlier, at));
    }

    private static boolean closedUnit(List<AnalyzedTokenReadings> earlier, int period) {
        return period > 0 && PERIOD.equals(earlier.get(period).getToken())
            && !earlier.get(period).isWhitespaceBefore()
            && CLOSED_UNITS.contains(lower(earlier.get(period - 1)));
    }

    private static String lower(AnalyzedTokenReadings token) {
        return token.getToken().toLowerCase(Locale.ROOT);
    }
}
