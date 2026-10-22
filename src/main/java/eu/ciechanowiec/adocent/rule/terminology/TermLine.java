package eu.ciechanowiec.adocent.rule.terminology;

import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One line of author wording, read for the multi-word terms it writes.
 *
 * <p>Wording inside double quotes is a label or a quotation that keeps the case its source gave it,
 * and wording in italics mentions words rather than using them, as in "the term is written
 * _approved budget_", so neither takes part in a term.
 *
 * <p>The line also knows where its markup rather than the author decides the case of a word: in link
 * text, which names its target in the case of that target, in a bold paragraph header, which is
 * written in sentence case, in a stretch written in title case, such as a table cell labeling a row,
 * and throughout a line whose markup dictates the case of all its words, such as a heading.
 *
 * @param wording  the line with everything that is not author wording blanked out
 * @param written  the same line as its author wrote it
 * @param dictated whether the markup of the line dictates the case of all its words
 */
record TermLine(String wording, String written, boolean dictated) {

    private static final char LOW_QUOTE = 0x201E;

    private static final char LEFT_QUOTE = 0x201C;

    private static final char RIGHT_QUOTE = 0x201D;

    private static final Pattern QUOTED = Pattern.compile(
        "\"[^\"]*\"|[%s%s][^%s]*%s|__.+?__|(?<![\\p{L}\\p{N}_])_[^_]+_(?![\\p{L}\\p{N}_])"
            .formatted(LOW_QUOTE, LEFT_QUOTE, RIGHT_QUOTE, RIGHT_QUOTE)
    );

    private static final Pattern LINK_TEXT = Pattern.compile("xref:[^\\[\\s]*\\[(.*?)]");

    private static final Pattern PARAGRAPH_HEADER = Pattern.compile("^\\s*(?:\\.+\\s+)?(\\*[^*]+\\*)");

    private static final Pattern SEGMENT = Pattern.compile("([^|]+)");

    private static final Pattern SEGMENT_WORD = Pattern.compile("\\p{L}[\\p{L}\\p{N}'\\u2019]*");

    /*
     * The short words title case leaves in lowercase, in English and in Polish.
     */
    private static final Set<String> MINOR = Set.of(
        "a", "an", "the", "and", "or", "nor", "but", "of", "for", "to", "in", "on", "at", "by", "from", "with",
        "as", "into", "via", "vs", "per", "than", "i", "oraz", "lub", "albo", "w", "we", "z", "ze", "na", "do",
        "od", "dla", "po", "przy", "o", "u", "za", "pod", "nad", "bez", "przez"
    );

    /**
     * Cuts the terms out of the line.
     *
     * @param reading the reading of words in the document's language
     * @return the runs of at least two term words, in the order the line writes them
     */
    List<List<TermWord>> runs(TermReading reading) {
        String text = unquoted(this.wording());
        Stream<MatchResult> marked = Stream.concat(
            LINK_TEXT.matcher(this.written()).results(), PARAGRAPH_HEADER.matcher(text).results()
        );
        List<MatchResult> labels = Stream.concat(marked, SEGMENT.matcher(text).results().filter(TermLine::titled))
            .toList();
        return new TermCut(this, text, reading, labels).runs();
    }

    /**
     * Blanks the wording inside quotation marks and italics, which quotes or mentions words rather
     * than using them.
     *
     * @param wording a line of author wording
     * @return the same line, position for position, with those spans blanked
     */
    static String unquoted(String wording) {
        return QUOTED.matcher(wording).replaceAll(quote -> " ".repeat(quote.group().length()));
    }

    /*
     * A stretch is written in title case when it has at least two words and each of them is either
     * capitalized or one of the short words title case leaves in lowercase.
     */
    private static boolean titled(MatchResult segment) {
        List<String> words = SEGMENT_WORD.matcher(segment.group()).results().map(MatchResult::group).toList();
        return words.size() > 1 && words.stream().allMatch(word -> MINOR.contains(word) || capital(word));
    }

    private static boolean capital(String word) {
        return !Character.isLowerCase(word.codePointAt(0));
    }
}
