package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A number written wholly in words, read with the cardinal lexicon the count comparison uses.
 *
 * <p>Only wording that is one complete cardinal expression and nothing else has a value. A word the
 * lexicon does not know, a digit, an incomplete magnitude or a second number leaves the wording
 * without one, so a reader of the value never compares a number it had to guess at.
 *
 * @param language the language whose cardinal words are read
 */
public record SpelledCount(Language language) {

    private static final String COUNT = "count:";

    private static final Pattern DIGIT = Pattern.compile("\\p{N}");

    private static final Pattern VALUE = Pattern.compile(Pattern.quote(COUNT) + "\\d+");

    /**
     * Reads the value of a number written in words.
     *
     * @param words the wording to read, holding the number alone
     * @return the integer the words state, absent when they are not exactly one cardinal expression
     */
    public Optional<BigInteger> value(String words) {
        String trimmed = words.strip();
        if (trimmed.isEmpty() || DIGIT.matcher(trimmed).find()) {
            return Optional.empty();
        }
        List<CountMatch> matches = new CountReading(trimmed, this.language(), this.language() == Language.POLISH)
            .matches();
        return matches.size() == 1 ? whole(matches.getFirst().signal(), trimmed.length()) : Optional.empty();
    }

    private static Optional<BigInteger> whole(SignalMatch signal, int length) {
        boolean complete = signal.offset() == 0 && signal.length() == length;
        return complete && VALUE.matcher(signal.name()).matches()
            ? Optional.of(new BigInteger(signal.name().substring(COUNT.length()))) : Optional.empty();
    }
}
