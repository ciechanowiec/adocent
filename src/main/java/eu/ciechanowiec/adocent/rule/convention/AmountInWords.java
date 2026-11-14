package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.QuotationLines;
import eu.ciechanowiec.adocent.facts.ConventionNumberMessage;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.SpelledCount;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Reports a number written in digits whose repetition in words states another number.
 *
 * <p>A contract, a decision or a judgment repeats a number in words, as in {@code 597 zł (słownie:
 * pięćset dziewięćdziesiąt siedem złotych)} or {@code $1,250 (in words: one thousand two hundred
 * fifty dollars)}, so that the two forms guard each other. When they disagree, the reader cannot
 * tell which one the document means. The marker {@code słownie} selects the Polish cardinal words
 * and {@code in words} the English ones. The words may close with the currency and with a fraction
 * in hundredths, such as {@code 00/100}, which a number without a fraction states as zero. Words that are not exactly
 * one cardinal expression, such as
 * a wording the lexicon does not know, are not compared, and neither is a number in a quotation.
 */
record AmountInWords() implements BuiltInCheck {

    private static final String NUMBER = "(?<number>\\d{1,3}(?:[ \\u00A0\\u202F.,]\\d{3})+"
        + "(?:[.,]\\d{1,2}|,-)?|\\d+(?:[.,]\\d{1,2}|,-)?)";

    private static final Pattern SPELLED = Pattern.compile(
        "(?iu)(?<![\\p{L}\\p{N}_.,])" + NUMBER + "(?<currency>\\h?[^\\s()\\d]{1,12})?\\h*"
            + "\\(\\h*(?<marker>słownie|in words)\\h*:?\\h*(?<words>[^()\\n]+?)\\h*\\)"
    );

    private static final Pattern TAIL = Pattern.compile(
        "(?iu)(?:[\\h,]+(?:z\\u0142(?:\\.|ot\\p{L}*)?|pln|eur|euro|usd|gbp|chf|dolar\\p{L}*|dollars?|euros?"
            + "|pounds?|funt\\p{L}*|frank\\p{L}*))?(?:[\\h,]+(?:i\\h+|and\\h+)?(?<hundredths>\\d{1,2})/100"
            + "(?:\\h+(?:gr\\.?|groszy|cents?))?)?\\h*$"
    );

    private static final Pattern FRACTION = Pattern.compile("[.,](\\d{1,2})$");

    private static final Pattern QUOTED = Pattern.compile("\"[^\"\\n]+\"");

    private static final Pattern NOT_DIGIT = Pattern.compile("\\D");

    @Override
    public RuleId id() {
        return ConventionChecks.rule("AmountInWords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        Set<Integer> quotes = new QuotationLines(parsed.document().source()).lines();
        return IntStream.rangeClosed(1, masked.count())
            .filter(index -> !quotes.contains(index))
            .mapToObj(index -> new WordedLine(masked.at(index)))
            .filter(line -> !line.wording().isBlank())
            .flatMap(line -> on(line, parsed.document().language()))
            .toList();
    }

    private static Stream<Finding> on(WordedLine line, Language language) {
        String text = line.wording();
        List<MatchResult> quotations = QUOTED.matcher(text).results().toList();
        return SPELLED.matcher(text).results()
            .filter(
                match -> quotations.stream()
                    .noneMatch(quote -> quote.start() < match.start() && match.end() < quote.end())
            ).flatMap(match -> disagreement(match, language).stream().map(message -> line.found(match, message)));
    }

    private static Optional<String> disagreement(MatchResult match, Language language) {
        Optional<Spelled> spelled = Optional.of(TAIL.matcher(match.group("words"))).filter(Matcher::find)
            .flatMap(tail -> Spelled.read(match, tail));
        Digits digits = Digits.read(match.group("number"));
        return spelled.filter(words -> !words.agrees(digits)).map(
            _ -> WordingCatalog.carried().formatted(
                ConventionNumberMessage.AMOUNT_WORDS, language, match.group("number"), match.group("words")
            )
        );
    }

    private static int hundredths(String written) {
        return Integer.parseInt(written.length() == 1 ? written + "0" : written);
    }

    /*
     * A number written in digits: its whole part and its hundredths, zero when it has no fraction.
     */
    private record Digits(BigInteger whole, int hundredths) {

        static Digits read(String number) {
            Matcher fraction = FRACTION.matcher(number);
            boolean fractional = fraction.find();
            String whole = fractional ? number.substring(0, fraction.start()) : number;
            return new Digits(
                new BigInteger(NOT_DIGIT.matcher(whole).replaceAll("")), fractional ? AmountInWords.hundredths(
                    fraction.group(1)
                ) : 0
            );
        }
    }

    /*
     * The same number written in words: its whole part and the hundredths the words state, if any.
     */
    private record Spelled(BigInteger whole, Optional<Integer> hundredths) {

        static Optional<Spelled> read(MatchResult match, Matcher tail) {
            Language language = "słownie".equals(match.group("marker").toLowerCase(Locale.ROOT))
                ? Language.POLISH : Language.ENGLISH;
            Optional<Integer> hundredths = Optional.ofNullable(tail.group("hundredths")).map(Integer::parseInt);
            return new SpelledCount(language).value(match.group("words").substring(0, tail.start()))
                .map(whole -> new Spelled(whole, hundredths));
        }

        boolean agrees(Digits digits) {
            return this.whole().equals(digits.whole())
                && this.hundredths().map(stated -> stated == digits.hundredths()).orElse(true);
        }
    }
}
