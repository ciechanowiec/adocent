package eu.ciechanowiec.adocent.document.prose;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A run of words joined without a space by a period, an underscore, a slash, or a backslash, as a
 * file name, a path, an option, or an identifier is written.
 *
 * <p>A reader takes such a run for one name, and the guideline sets a name of this kind in
 * monospace. A spelling rule reads it as several words instead, and objects to each piece it does
 * not know, with corrections that would break the name. Whether a run is a technical literal is
 * decided by how its pieces are joined, and any of these makes it one.
 *
 * <ul>
 * <li>An underscore or a backslash between two words, or a backslash in front of the first.</li>
 * <li>A slash in front of the first word, or two slashes, as a path has them.</li>
 * <li>A period between two words, when one of the words holds three letters in a row, as in
 * {@code hello.dvi} or {@code example.org}.</li>
 * </ul>
 *
 * <p>A single slash between two words, as in {@code and/or} or {@code µg/m3}, and a period between
 * short pieces, as in {@code Dz.U} or {@code m.in}, join prose rather than a name. The pieces may be
 * joined through an inline passthrough, as in {@code Core++\++E2E}, which shows its sign as written,
 * and a word may hold a soft hyphen, which a reader doesn't see.
 *
 * <p>A period between two words of a run joined at least twice, as in {@code Client.Tests.Core}, is
 * part of the name rather than the end of a sentence, and so is the period of an abbreviation whose
 * second part is one capital closed by a period, as in {@code Dz.U.}. A single join, as in
 * {@code end.Next}, may still be two sentences written without a space.
 *
 * @param start   where the run starts in the text it was read from
 * @param end     where the run ends in that text, exclusive
 * @param written the run as the text holds it
 */
public record TechnicalToken(int start, int end, String written) {

    private static final String SEGMENT = "[\\p{L}\\p{N}][\\p{L}\\p{N}\\u00AD]*(?:-[\\p{L}\\p{N}\\u00AD]+)*";

    private static final String JOINER = "(?:\\+\\+)?[._/\\\\](?:\\+\\+)?";

    private static final Pattern RUN = Pattern.compile(
        "(?<![\\p{L}\\p{N}])(?:[/\\\\](?:\\+\\+)?)?" + SEGMENT + "(?:" + JOINER + SEGMENT + ")*"
            + "(?:(?:\\+\\+)?[/\\\\](?![\\p{L}\\p{N}]))?"
    );

    private static final Pattern NAMED_JOIN = Pattern.compile("[\\p{L}\\p{N}][_\\\\][\\p{L}\\p{N}]|^\\\\");

    private static final Pattern PATH = Pattern.compile("^/|/.*/");

    private static final Pattern DOTTED = Pattern.compile("[\\p{L}\\p{N}]\\.[\\p{L}\\p{N}]");

    private static final Pattern WORDED = Pattern.compile("\\p{L}{3}");

    private static final Pattern JOIN = Pattern.compile("[\\p{L}\\p{N}][._/\\\\](?=[\\p{L}\\p{N}])");

    private static final Pattern ABBREVIATED = Pattern.compile("\\p{Lu}\\.");

    private static final String PASSTHROUGH = "++";

    private static final char SOFT_HYPHEN = 0x00AD;

    private static final int CHAIN = 2;

    /**
     * Reads every run of words joined without a space in a text.
     *
     * @param text the text to read
     * @return the runs in the order the text holds them, including a single word standing alone
     */
    public static List<TechnicalToken> in(String text) {
        return RUN.matcher(text).results()
            .map(found -> new TechnicalToken(found.start(), found.end(), found.group()))
            .toList();
    }

    /**
     * Says whether a capital that opens what looks like a new sentence after a period without a space
     * belongs to one name with the words before it.
     *
     * @param text    the text to read
     * @param capital where the capital stands, right after the period
     * @return whether the period is part of a chained name or an abbreviation such as {@code Dz.U.}
     */
    public static boolean joining(String text, int capital) {
        return ABBREVIATED.matcher(text).region(capital, text.length()).lookingAt()
            || in(text).stream().anyMatch(token -> token.start() < capital && capital < token.end() && token.chained());
    }

    /**
     * Marks every place of a text that falls inside a name joined at least twice, past the character
     * the name opens on.
     *
     * @param text the text to read
     * @return for each offset of the text, whether a sentence boundary there would divide a name
     */
    public static boolean[] interior(String text) {
        boolean[] interior = new boolean[text.length()];
        in(text).stream().filter(TechnicalToken::chained)
            .forEach(token -> Arrays.fill(interior, token.start() + 1, token.end(), true));
        return interior;
    }

    /**
     * Says whether the run is a technical literal: a file name, a path, an option or an identifier.
     *
     * @return whether the run is joined the way a name is joined
     */
    public boolean literal() {
        String shown = this.shown();
        boolean dotted = DOTTED.matcher(shown).find() && WORDED.matcher(shown).find();
        return dotted || NAMED_JOIN.matcher(shown).find() || PATH.matcher(shown).find();
    }

    /**
     * Gives the run as a reader is shown it, without the marks of an inline passthrough and without a
     * soft hyphen, which a reader doesn't see inside a word.
     *
     * @return the run without its passthrough marks and soft hyphens
     */
    public String shown() {
        return this.written().replace(PASSTHROUGH, "").replace(String.valueOf(SOFT_HYPHEN), "");
    }

    /**
     * Says whether the run holds one span of text, a place inside the text it was read from.
     *
     * @param from where the span starts
     * @param to   where the span ends, exclusive
     * @return whether the span lies wholly inside the run
     */
    public boolean holds(int from, int to) {
        return this.start() <= from && to <= this.end();
    }

    private boolean chained() {
        return JOIN.matcher(this.shown()).results().count() >= CHAIN;
    }
}
