package eu.ciechanowiec.adocent.rule.citation;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One entry of the closed catalog of inference signals.
 *
 * <p>An entry is written either as a whole word or as a stem the corpus marks with a trailing
 * asterisk. A spelled count also carries the {@code count:} prefix, which keeps it out of a
 * hyphenated compound such as {@code two-factor}. The stem form is what carries an inflected
 * language: a Polish universal quantifier is one signal written a dozen ways, and every one of
 * those ways stands for the same claim about the whole set. The name of a stem entry is the stem
 * itself, so every inflection of it compares equal.
 *
 * <p>A numeral names the digits it matched rather than the entry it came from, because a claim of
 * eight and a claim of nine are two different counts and a quote stating one does not state the
 * other.
 *
 * @param name    the name every match of this entry is compared under
 * @param written the expression that finds the entry in a stretch of text
 * @param kind    how the entry is matched and named
 */
record ClaimSignal(String name, Pattern written, Kind kind) {

    private static final String COUNT = "count:";
    private static final String STEM = "*";
    private static final String TAIL = "(?![\\p{L}\\p{N}_])";
    private static final String COUNT_EDGE = "[\\p{L}\\p{N}_-]";
    private static final String NUMERAL_EDGE = "[\\p{L}\\p{N}_]";
    private static final String BYTE_UNIT = "(?i:[KMGT]B)";
    private static final String GROUPED = "\\p{N}{1,3}(?:[, \\x{00A0}\\x{202F}]\\p{N}{3})+";
    private static final Pattern GROUPING = Pattern.compile("[,\\s\\x{00A0}\\x{202F}]");

    /**
     * Reads one entry of a corpus.
     *
     * @param entry the entry, which is a whole word or a stem marked with a trailing asterisk
     * @return the signal that entry stands for
     */
    static ClaimSignal of(String entry) {
        if (entry.startsWith(COUNT)) {
            return word(entry.substring(COUNT.length()), Kind.SPELLED_COUNT);
        }
        return word(entry, Kind.TERM);
    }

    private static ClaimSignal word(String configured, Kind kind) {
        boolean stem = configured.endsWith(STEM);
        String bare = stem
            ? configured.substring(0, configured.length() - STEM.length())
            : configured;
        return new ClaimSignal(
            bare,
            compiled(
                "%s%s%s%s".formatted(
                    kind.opening(),
                    Pattern.quote(bare),
                    stem ? "\\p{L}*" : "",
                    kind.closing()
                )
            ),
            kind
        );
    }

    /**
     * Gives the signal that every run of digits stands for.
     *
     * @return the numeral signal, whose every match names the digits it matched
     */
    static ClaimSignal numerals() {
        String ending = "(?:(?=%s\\b)|(?!%s))".formatted(BYTE_UNIT, NUMERAL_EDGE);
        String expression = "(?<!%s)(?:%s|\\p{N}+)%s"
            .formatted(NUMERAL_EDGE, GROUPED, ending);
        return new ClaimSignal("", compiled(expression), Kind.NUMERIC_COUNT);
    }

    /**
     * Finds every place this signal is written in a stretch of text.
     *
     * @param text         the stretch to read
     * @param decimalComma whether authored prose uses a comma as its decimal separator
     * @return the matches, in the order they are written
     */
    Stream<SignalMatch> in(CharSequence text, boolean decimalComma) {
        CharSequence searched = this.kind() == Kind.NUMERIC_COUNT
            ? new NumericCountWording(text, decimalComma).masked()
            : text;
        return this.written()
            .matcher(searched)
            .results()
            .map(
                match -> new SignalMatch(
                    this.matchedName(match.group()),
                    match.start(),
                    match.end() - match.start()
                )
            );
    }

    private String matchedName(String matched) {
        return this.kind() == Kind.NUMERIC_COUNT
            ? GROUPING.matcher(matched).replaceAll("").toLowerCase(Locale.ROOT)
            : this.name();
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

    private enum Kind {

        TERM("\\b", TAIL),
        SPELLED_COUNT("(?<!%s)".formatted(COUNT_EDGE), "(?!%s)".formatted(COUNT_EDGE)),
        NUMERIC_COUNT("", "");

        private final String opening;
        private final String closing;

        Kind(String opening, String closing) {
            this.opening = opening;
            this.closing = closing;
        }

        private String opening() {
            return this.opening;
        }

        private String closing() {
            return this.closing;
        }
    }
}
