package eu.ciechanowiec.adocent.document.engine;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/*
 * The characters a line of prose prints, which are fewer than the characters its source holds.
 *
 * The target of a link or a cross reference is not printed when the link has text of its own, and
 * neither are the marks that set a word in bold, italics or a monospaced face, nor an inline anchor.
 * Counting them would set a page of prose that cites much as if it held far more words than it does.
 */
@UtilityClass
final class PrintedText {

    private static final List<Map.Entry<Pattern, String>> UNPRINTED = List.of(
        Map.entry(Pattern.compile("\\[\\[[^]]*]]"), ""),
        Map.entry(Pattern.compile("(?:xref|link|mailto|kbd|btn|menu|pass|footnote):[^\\[\\s]*\\[([^]]*)]"), "$1"),
        Map.entry(Pattern.compile("(?:https?|ftp)://[^\\[\\s]+\\[([^]]+)]"), "$1"),
        Map.entry(Pattern.compile("<<[^,>]+,\\s*([^>]+)>>"), "$1"),
        Map.entry(Pattern.compile("<<([^>]+)>>"), "$1"),
        Map.entry(Pattern.compile("(?U)[`*]|(?<!\\w)_|_(?!\\w)|\\+\\+|#(?=\\w)|(?<=\\w)#"), "")
    );

    /*
     * The characters of body text a point of width holds, in the serif face of the theme.
     */
    private static final double CHARACTERS_PER_POINT = 96 / PrintedPictures.WIDTH;

    /*
     * The characters a wrapped line leaves empty at its end, since a word that does not fit moves
     * whole to the next line: about half a word.
     */
    private static final double WRAP_LOSS = 3.5;

    private static final double NARROWEST = 4;

    static int length(String source) {
        String printed = source;
        for (Map.Entry<Pattern, String> unprinted : UNPRINTED) {
            printed = unprinted.getKey().matcher(printed).replaceAll(unprinted.getValue());
        }
        return printed.length();
    }

    /*
     * The characters of body text a line of the given width holds once words are wrapped whole.
     */
    static double perLine(double width) {
        return Math.max(NARROWEST, width * CHARACTERS_PER_POINT - WRAP_LOSS);
    }

    /*
     * The lines a text of the given length wraps to at the given characters to a line, at least one.
     */
    static double lines(int length, double perLine) {
        return Math.max(1, Math.ceil(length / perLine));
    }
}
