package eu.ciechanowiec.adocent.convert;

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
final class WordRun {

    private static final Pattern RUNS = Pattern.compile("(?U)<w:r\\b[^>]*>.*?</w:r>", Pattern.DOTALL);

    private static final Pattern TEXTS = Pattern.compile("<w:t[^>]*>([^<]*)</w:t>");

    /**
     * Names the shape of one run.
     *
     * @return the shape of a run
     */
    static Pattern runs() {
        return RUNS;
    }

    /**
     * Reads everything one piece of a document says.
     *
     * @param xml the piece to read
     * @return what it says, with nothing between what its runs each say
     */
    static String text(String xml) {
        return TEXTS.matcher(xml).results().map(run -> run.group(1)).collect(Collectors.joining());
    }

    /**
     * Tells whether one piece of a document says anything at all.
     *
     * @param xml the piece to read
     * @return whether any of its runs says something other than space
     */
    static boolean speaks(String xml) {
        return TEXTS.matcher(xml).results().anyMatch(run -> !run.group(1).isBlank());
    }
}
