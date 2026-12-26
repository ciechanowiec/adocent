package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * The runs of text a piece of a converted DOCX is made of.
 *
 * <p>A run is the smallest piece of a document that reads the same way throughout, and several of the
 * corrections decide what to do with a paragraph or a run by reading the text of it. What a piece says
 * is every piece of text it carries, joined, because a word processor is free to break one written
 * word across as many runs as it likes.
 */
@UtilityClass
public final class WordRun {

    private static final Pattern RUNS = Pattern.compile("(?U)<w:r\\b[^>]*>.*?</w:r>", Pattern.DOTALL);

    private static final Pattern TEXTS = Pattern.compile("<w:t[^>]*>([^<]*)</w:t>");

    private static final String PROPERTIES_CLOSING = "</w:rPr>";

    /**
     * Names the shape of one run.
     *
     * @return the shape of a run
     */
    public static Pattern runs() {
        return RUNS;
    }

    /**
     * Reads everything one piece of a document says.
     *
     * @param xml the piece to read
     * @return what it says, with nothing between what its runs each say
     */
    public static String text(String xml) {
        return TEXTS.matcher(xml).results().map(run -> run.group(1)).collect(Collectors.joining());
    }

    /**
     * Writes one property last into the properties of every run of a piece, opening properties for a
     * run that declares none.
     *
     * <p>The property closes the properties of a run, which is where a word processor reads a property
     * relative to the weight and the slant named before it.
     *
     * @param xml      the piece to write into
     * @param property the property to write
     * @return the piece, every run of it carrying the property
     */
    public static String carrying(String xml, String property) {
        return new XmlRewrite(RUNS).in(xml, run -> carried(run.group(), property));
    }

    /**
     * Tells whether one piece of a document says anything at all.
     *
     * @param xml the piece to read
     * @return whether any of its runs says something other than space
     */
    public static boolean speaks(String xml) {
        return TEXTS.matcher(xml).results().anyMatch(run -> !run.group(1).isBlank());
    }

    private static String carried(String run, String property) {
        if (run.contains(PROPERTIES_CLOSING)) {
            return XmlRewrite.once(run, PROPERTIES_CLOSING, property + PROPERTIES_CLOSING);
        }
        int opening = run.indexOf('>') + 1;
        return run.substring(0, opening) + "<w:rPr>" + property + PROPERTIES_CLOSING + run.substring(opening);
    }
}
