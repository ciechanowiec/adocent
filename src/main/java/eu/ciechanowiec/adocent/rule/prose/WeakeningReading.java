package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The words of one language that weaken a claim, and the context each is reported in.
 *
 * <p>An emphasizing word is reported wherever the writer wrote it, because it never carries
 * information in documentation. A degree word is reported only directly before a word the dictionary
 * reads with one of the grading tags, so that it grades that word rather than standing in a fixed
 * phrase such as quite a few. A word may also be cancelled by the words written before it, as the
 * very in the very first names an exact thing rather than a degree.
 *
 * <p>A word inside a quotation is the wording of someone else, and a capital in the middle of a
 * sentence makes the word part of a name, such as Really Simple Security, so neither is reported.
 *
 * @param word       the expression matching each word of the language
 * @param emphasis   the words reported wherever they stand
 * @param grading    the tag prefixes of a word a degree word grades
 * @param cancelling the written context before a word that cancels it, by the word in lowercase
 * @param readings   the dictionary of the language
 */
record WeakeningReading(
    Pattern word, Set<String> emphasis, Set<String> grading, Map<String, Pattern> cancelling, WordReadings readings
) {

    private static final String MARKS = "[*_]*";

    private static final Pattern NEXT = Pattern.compile("^" + MARKS + "\\s+" + MARKS + "(?<word>\\p{L}+)");

    /*
     * A sentence opens at the start of the prose of a line or after terminal punctuation, with any
     * opening quotation mark, parenthesis or emphasis between the two.
     */
    private static final Pattern OPENING = Pattern.compile("(?:^|[.!?:])[\\s\"'`(*_\\u201E\\u201C]*$");

    /*
     * An AsciiDoc quotation in double or single curved quotes, a straight double quotation, and a
     * quotation in typographic marks as English and Polish print them.
     */
    private static final Pattern QUOTED = Pattern.compile(
        "\"`[^\\n]*?`\"|'`[^\\n]*?`'|\"[^\"\\n]*\"|\\u201E[^\\u201D\\n]*\\u201D|\\u201C[^\\u201D\\n]*\\u201D"
    );

    private static final String DEFINITE
        = "(?:^|[^\\p{L}])(?:the|this|these|those|my|your|his|its|our|their)" + MARKS + "\\s+" + MARKS + "$";

    WeakeningReading {
        emphasis = Set.copyOf(emphasis);
        grading = Set.copyOf(grading);
        cancelling = Map.copyOf(cancelling);
    }

    /**
     * Reads English, where very and quite grade an adjective or an adverb.
     *
     * @return the English reading
     */
    static WeakeningReading english() {
        return new WeakeningReading(
            words("really|actually|very|quite"),
            Set.of("really", "actually"),
            Set.of("JJ", "RB"),
            Map.of(
                "very", before(DEFINITE),
                "quite", before("(?:" + DEFINITE + ")|(?:^|[^\\p{L}])not" + MARKS + "\\s+" + MARKS + "$")
            ),
            new WordReadings(Language.ENGLISH)
        );
    }

    /**
     * Reads Polish, where bardzo, niezwykle, dość and dosyć grade an adjective or an adverb.
     *
     * <p>Tak naprawdę is a filler phrase the Polish filler check reports whole, so its naprawdę is
     * left to that check.
     *
     * @return the Polish reading
     */
    static WeakeningReading polish() {
        return new WeakeningReading(
            words("naprawdę|bardzo|niezwykle|dosyć|dość"),
            Set.of("naprawdę"),
            Set.of("adj", "adv"),
            Map.of("naprawdę", before("(?:^|[^\\p{L}])tak\\s+$")),
            new WordReadings(Language.POLISH)
        );
    }

    /**
     * Finds every weakening word the prose of one line carries.
     *
     * @param line the line to read
     * @return one finding at each reported word
     */
    Stream<Finding> found(ProseLine line) {
        String text = line.unmarked();
        return this.word().matcher(text).results()
            .filter(match -> !quoted(line, match))
            .filter(match -> !named(text, match))
            .filter(match -> !this.cancelled(text, match))
            .filter(match -> this.reported(line, text, match))
            .map(
                match -> line.found(
                    match,
                    "'%s' weakens the claim without stating its limits; state the claim directly or give its limits"
                        .formatted(line.matched(match))
                )
            );
    }

    private boolean cancelled(String text, MatchResult match) {
        return Optional.ofNullable(this.cancelling().get(lower(match)))
            .filter(context -> context.matcher(text.substring(0, match.start())).find()).isPresent();
    }

    private boolean reported(ProseLine line, String text, MatchResult match) {
        return this.emphasis().contains(lower(match)) || this.graded(line, text, match.end());
    }

    /*
     * The word after a degree word counts only when the author wrote nothing between the two that the
     * prose view hides, such as a monospaced span, since the degree word then grades the hidden text.
     */
    private boolean graded(ProseLine line, String text, int end) {
        Matcher next = NEXT.matcher(text.substring(end));
        if (!next.find()) {
            return false;
        }
        int start = end + next.start("word");
        boolean unbroken = line.wording().substring(end, start).contentEquals(
            line.written().text().substring(end, start)
        );
        return unbroken && this.readings().of(next.group("word")).stream().anyMatch(
            reading -> this.grading().stream().anyMatch(tag -> WordReadings.tagged(reading, tag))
        );
    }

    private static boolean named(String text, MatchResult match) {
        return Character.isUpperCase(match.group().codePointAt(0))
            && !OPENING.matcher(text.substring(0, match.start())).find();
    }

    private static boolean quoted(ProseLine line, MatchResult match) {
        return QUOTED.matcher(line.written().text()).results()
            .anyMatch(quotation -> quotation.start() < match.start() && match.end() < quotation.end());
    }

    private static String lower(MatchResult match) {
        return match.group().toLowerCase(Locale.ROOT);
    }

    private static Pattern words(String alternatives) {
        return Pattern.compile(
            "(?<![\\p{L}\\p{N}_-])(?:" + alternatives + ")(?![\\p{L}\\p{N}_-])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        );
    }

    private static Pattern before(String context) {
        return Pattern.compile(context, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
