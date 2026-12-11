package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Numeric and ordinary word tokens after dates, decimals and identifiers have been protected.
 *
 * @param text the source wording, with excluded numeric forms blanked at their original positions
 */
record CountTokens(String text) {

    private static final String GROUPED = "\\p{Nd}{1,3}(?:[, \\x{00A0}\\x{202F}]\\p{Nd}{3})+";

    private static final Pattern TOKENS = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{N}_])(?:" + GROUPED + "|\\p{Nd}+)(?:(?=(?i:[KMGT]B)\\b)|(?![\\p{L}\\p{N}_]))"
            + "|(?<![\\p{L}\\p{N}_])\\p{L}[\\p{L}\\p{M}]*(?![\\p{L}\\p{N}_])"
    );

    private static final Pattern GROUPING = Pattern.compile("[,\\s\\x{00A0}\\x{202F}]");

    List<CountToken> all() {
        return TOKENS.matcher(this.text()).results().map(CountTokens::token).toList();
    }

    private static CountToken token(MatchResult matched) {
        String text = matched.group();
        return new CountToken(text, matched.start(), matched.end(), readings(text));
    }

    private static Map<Language, CountWord> readings(String text) {
        if (Character.isDigit(text.codePointAt(0))) {
            String digits = GROUPING.matcher(text).replaceAll("").codePoints()
                .mapToObj(point -> Integer.toString(Character.digit(point, 10))).collect(Collectors.joining());
            CountWord number = new CountWord(
                new BigInteger(digits), CountWord.Kind.DIGITS, true
            );
            return Map.of(Language.ENGLISH, number, Language.POLISH, number);
        }
        return Arrays.stream(Language.values()).flatMap(
            language -> new CountLexicon(language).word(text).stream().map(word -> Map.entry(language, word))
        ).collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
