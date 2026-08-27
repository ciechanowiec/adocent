package eu.ciechanowiec.adocent.rule.citation;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One entry of the closed catalog of inference signals.
 *
 * <p>An entry is written either as a whole word or as a stem the corpus marks with a trailing
 * asterisk. The stem form is what carries an inflected language: a Polish universal quantifier is
 * one signal written a dozen ways, and every one of those ways stands for the same claim about the
 * whole set. The name of a stem entry is the stem itself, so every inflection of it compares equal.
 *
 * <p>A numeral names the digits it matched rather than the entry it came from, because a claim of
 * eight and a claim of nine are two different counts and a quote stating one does not state the
 * other.
 *
 * @param name    the name every match of this entry is compared under
 * @param written the expression that finds the entry in a stretch of text
 * @param surface whether a match names the wording it matched rather than the entry
 */
record ClaimSignal(String name, Pattern written, boolean surface) {

    private static final String STEM = "*";

    private static final String TAIL = "(?![\\p{L}\\p{N}_])";

    /**
     * Reads one entry of a corpus.
     *
     * @param entry the entry, which is a whole word or a stem marked with a trailing asterisk
     * @return the signal that entry stands for
     */
    static ClaimSignal of(String entry) {
        boolean stem = entry.endsWith(STEM);
        String bare = stem ? entry.substring(0, entry.length() - STEM.length()) : entry;
        return new ClaimSignal(
            bare,
            compiled("\\b%s%s%s".formatted(Pattern.quote(bare), stem ? "\\p{L}*" : "", TAIL)),
            false
        );
    }

    /**
     * Gives the signal that every run of digits stands for.
     *
     * @return the numeral signal, whose every match names the digits it matched
     */
    static ClaimSignal numerals() {
        return new ClaimSignal("", compiled("\\b\\p{N}+\\b"), true);
    }

    /**
     * Finds every place this signal is written in a stretch of text.
     *
     * @param text the stretch to read
     * @return the matches, in the order they are written
     */
    Stream<SignalMatch> in(CharSequence text) {
        return this.written()
            .matcher(text)
            .results()
            .map(
                match -> new SignalMatch(
                    this.surface() ? match.group().toLowerCase(Locale.ROOT) : this.name(),
                    match.start(),
                    match.end() - match.start()
                )
            );
    }

    /*
     * Every signal is read case-insensitively over the whole of Unicode, because the corpora are
     * written in lower case and one of the two languages inflects in letters ASCII does not carry.
     */
    private static Pattern compiled(String written) {
        return Pattern.compile(
            written,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
        );
    }
}
