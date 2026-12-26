package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One line of author wording, read for the multi-word terms it writes.
 *
 * <p>Wording inside quotation marks is a label, a quotation or a title that keeps the case its
 * source gave it, and wording in italics mentions words rather than using them, as in "the term is
 * written _approved budget_", so neither takes part in a term. This holds for single quotation marks
 * as well, which AsciiDoc writes as {@code '`...`'}, as in a regulation quoted by its official title.
 * Such a quotation is found in the line as written, because the wording shows its quote characters
 * as the character an apostrophe is written with.
 *
 * <p>The line also knows where its markup rather than the author decides the case of a word: in the
 * text of a cross-reference, which names its target in the case of that target, in link text that
 * quotes a title, mostly of capitalized words, as {@code [FreeBSD Basics^]} does, in a bold paragraph
 * header, which is written in sentence case, in a stretch written in title case, such as a table cell
 * labeling a row, and throughout a line whose markup dictates the case of all its words, such as a
 * heading.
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

    private static final Pattern SINGLE_QUOTED = Pattern.compile("'`[^\\n]+?`'");

    private static final Pattern LINK_TEXT = Pattern.compile("xref:[^\\[\\s]*\\[(.*?)]");

    private static final Pattern TITLE_LINK = Pattern.compile(
        "(?U)\\b(?:https?|ftp|irc|file|mailto|link):[^\\[\\s]*\\[([^]]*)]"
    );

    private static final Pattern PARAGRAPH_HEADER = Pattern.compile("^\\s*(?:\\.+\\s+)?(\\*[^*]+\\*)");

    private static final Pattern SEGMENT = Pattern.compile("([^|]+)");

    private static final Pattern SEGMENT_WORD = Pattern.compile("\\p{L}[\\p{L}\\p{N}'\\u2019]*");

    /*
     * The short words title case leaves in lowercase, in English and in Polish.
     */
    private static final Set<String> MINOR = Set.copyOf(new LexicalCorpus("terminology/title-minor-words").strings());

    /**
     * Cuts the terms out of the line.
     *
     * @param reading the reading of words in the document's language
     * @return the runs of at least two term words, in the order the line writes them
     */
    List<List<TermWord>> runs(TermReading reading) {
        return this.cut(reading).runs();
    }

    /**
     * Prepares the cutting of the line, which also knows where the line dictates the case of a word.
     *
     * @param reading the reading of words in the document's language
     * @return the cutting of the line
     */
    TermCut cut(TermReading reading) {
        String text = this.singleUnquoted(unquoted(this.wording()));
        Stream<MatchResult> links = Stream.concat(
            LINK_TEXT.matcher(this.written()).results(),
            TITLE_LINK.matcher(this.written()).results().filter(TermLine::title)
        );
        Stream<MatchResult> marked = Stream.concat(links, PARAGRAPH_HEADER.matcher(text).results());
        List<MatchResult> labels = Stream.concat(marked, SEGMENT.matcher(text).results().filter(TermLine::titled))
            .toList();
        return new TermCut(this, text, reading, labels);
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
     * The wording and the line as written are the same line position for position, so a quotation
     * found in the written line is blanked at the same place in the wording.
     */
    private String singleUnquoted(String text) {
        StringBuilder blanked = new StringBuilder(text);
        SINGLE_QUOTED.matcher(this.written()).results()
            .filter(quotation -> quotation.end() <= blanked.length())
            .forEach(
                quotation -> blanked.replace(
                    quotation.start(), quotation.end(), " ".repeat(quotation.end() - quotation.start())
                )
            );
        return blanked.toString();
    }

    /*
     * A stretch is written in title case when it has at least two words and each of them is either
     * capitalized or one of the short words title case leaves in lowercase.
     */
    private static boolean titled(MatchResult segment) {
        List<String> words = SEGMENT_WORD.matcher(segment.group()).results().map(MatchResult::group).toList();
        return words.size() > 1 && words.stream().allMatch(word -> MINOR.contains(word) || capital(word));
    }

    /*
     * Link text is a title when it opens with a capital, has at least two words and most of the words
     * title case would capitalize are capitalized. Link text such as "your Online Account" opens with
     * the sentence around it rather than with a title.
     */
    private static boolean title(MatchResult link) {
        List<String> words = SEGMENT_WORD.matcher(link.group(1)).results()
            .map(MatchResult::group)
            .filter(word -> !MINOR.contains(word))
            .toList();
        long capitals = words.stream().filter(TermLine::capital).count();
        return words.size() > 1 && capital(words.getFirst()) && capitals * 2 > words.size();
    }

    private static boolean capital(String word) {
        return !Character.isLowerCase(word.codePointAt(0));
    }
}
