package eu.ciechanowiec.adocent.rule.source.search;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Words that a page or a recognized picture divides across lines, joined the way a reader joins them.
 *
 * <p>Typesetting divides a long word at the end of a line and marks the division with a hyphen. The
 * hyphen belongs to the layout of the page rather than to its wording, and a quote writes the word
 * whole, so the hyphen and the line break after it are removed wherever a letter stands on both sides
 * of them: {@code regu-} ending one line and {@code lation} opening the next read as {@code regulation}.
 *
 * <p>Polish typesetting repeats the hyphen of a compound divided at its own hyphen at the start of the
 * next line, so {@code społeczno-} followed by {@code -gospodarczy} reads as {@code społeczno-gospodarczy}.
 * A compound divided at its own hyphen without that repetition reads without its hyphen, which is the one
 * division this joining cannot tell apart from a divided word.
 *
 * <p>A hyphen that ends a line before a conjunction stands for a word left out rather than for a divided
 * one, as in {@code pre-} before {@code and post-war} or {@code dwu-} before {@code i trzyletni}, so it is
 * left as it is. The conjunctions are {@code and}, {@code or} and {@code nor}, and {@code i}, {@code lub},
 * {@code albo}, {@code oraz}, {@code ani}, {@code czy} and {@code bądź}.
 *
 * <p>A division across a page break is left as it is, because the end of a page is what a locator naming
 * pages counts. A digit on either side of the hyphen leaves it as well, since a range such as
 * {@code 2014-2020} divided at its hyphen is no divided word.
 */
@UtilityClass
public final class LineEndHyphens {

    private static final Pattern REPEATED = Pattern.compile("(?<=\\p{L})-\\n-(?=\\p{L})");

    private static final Pattern DIVIDED = Pattern.compile(
        "(?<=\\p{L})[-\\u2010\\u00AD]\\n(?=\\p{L})(?!(?:and|or|nor|i|lub|albo|oraz|ani|czy|bądź)(?![\\p{L}\\p{N}]))"
    );

    private static final String HYPHEN = "-";

    private static final String NOTHING = "";

    /**
     * Joins the words a text divides at the ends of its lines.
     *
     * @param text the text a page or a recognized picture yields, with a line feed ending each line
     * @return the text with every divided word written whole
     */
    public static String joined(String text) {
        return DIVIDED.matcher(REPEATED.matcher(text).replaceAll(HYPHEN)).replaceAll(NOTHING);
    }
}
