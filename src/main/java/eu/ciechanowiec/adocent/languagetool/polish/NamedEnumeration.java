package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.rules.RuleMatch;

/**
 * A plural noun followed by an enumeration of code labels or capitalized names.
 *
 * <p>The upstream introductory-phrase rule recognizes ordinary lists through matching case tags.
 * Code delimiters and foreign names can lack those tags. A plural head and a complete coordinated
 * list establish that the reported comma separates labels. A singular or ambiguous head, an
 * incomplete list or a comma following the whole list leaves the finding intact.
 */
@UtilityClass
public final class NamedEnumeration {

    private static final String RULE = "POZA_TYM";

    private static final String CODE_BODY = "[^`\\r\\n]+(?<!\\\\)";

    private static final String CODE = "(?<![\\\\`])(?:``" + CODE_BODY + "``|`" + CODE_BODY + "`)(?!`)";

    private static final String NAME = "\\p{Lu}[\\p{L}\\p{N}_-]*";

    private static final Pattern LABEL = Pattern.compile(CODE + "|" + NAME);

    private static final List<Pattern> LISTS = List.of(enumeration(CODE), enumeration(NAME));

    /**
     * Keeps the match unless its comma separates labels belonging to one plural head.
     *
     * @param match the upstream match before source offsets are restored
     * @return whether the match remains a finding
     */
    public static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !enumerated(match);
    }

    private static Pattern enumeration(String label) {
        return Pattern.compile(
            "(?<![\\p{L}\\p{N}_`\\\\])(?<head>\\p{L}+)\\h+(?<items>" + label
                + "(?:\\h*,\\h*" + label + ")+\\h+(?<conjunction>\\p{L}+)\\h+" + label + ")"
                + "(?![\\p{L}\\p{N}_`-])"
        );
    }

    private static boolean enumerated(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> enumerations(sentence.getText()))
            .anyMatch(found -> listedComma(match, found));
    }

    private static Stream<MatchResult> enumerations(String sentence) {
        // The engine can select an earlier comma and omit the overlapping finding at the list's end.
        return LISTS.stream().flatMap(pattern -> pattern.matcher(sentence).results())
            .filter(found -> plural(found.group("head")))
            .filter(found -> conjunction(found.group("conjunction")))
            .filter(found -> !sentence.substring(found.end()).stripLeading().startsWith(","));
    }

    private static boolean plural(String word) {
        List<AnalyzedToken> readings = new WordReadings(Language.POLISH).of(word);
        return readings.stream().anyMatch(reading -> WordReadings.tagged(reading, "subst:pl:"))
            && readings.stream().noneMatch(reading -> WordReadings.tagged(reading, "subst:sg:"));
    }

    private static boolean conjunction(String word) {
        return new WordReadings(Language.POLISH).of(word).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, "conj"));
    }

    private static boolean listedComma(RuleMatch match, MatchResult found) {
        return MarkedTokens.of(match).stream().filter(token -> ",".equals(token.getToken()))
            .mapToInt(token -> token.getStartPos() - found.start("items")).max().stream()
            .anyMatch(position -> separator(found.group("items"), position));
    }

    private static boolean separator(String items, int position) {
        boolean inside = position >= 0 && position < items.length();
        return inside && items.charAt(position) == ','
            && LABEL.matcher(items).results()
                .noneMatch(label -> label.start() <= position && position < label.end());
    }
}
