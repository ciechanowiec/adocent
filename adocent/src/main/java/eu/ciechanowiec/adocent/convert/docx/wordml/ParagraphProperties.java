package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The properties one paragraph of a converted DOCX declares for itself.
 *
 * <p>A word processor reads the properties of a paragraph as a strict sequence, so a property written
 * out of turn is a property a word processor refuses. Everything written into a paragraph from here
 * therefore goes in beside the property it has to follow rather than wherever it fits.
 */
@UtilityClass
public final class ParagraphProperties {

    private static final Pattern DECLARED = Pattern.compile(
        "(?U)<w:pPr\\b[^>]*>(.*?)</w:pPr>", Pattern.DOTALL
    );

    private static final Pattern STYLE = Pattern.compile("(?U)<w:pStyle\\b[^>]*/>");

    private static final String KEEP_NEXT = "<w:keepNext />";

    private static final String KEPT = "<w:keepNext";

    /**
     * Reads what a paragraph declares for itself.
     *
     * @param paragraph the paragraph to read
     * @return what stands between its property tags, or nothing where it declares nothing
     */
    public static Optional<String> in(String paragraph) {
        Matcher declared = DECLARED.matcher(paragraph);
        return declared.find() ? Optional.of(declared.group(1)) : Optional.empty();
    }

    /**
     * Keeps a paragraph on the page with the paragraph that follows it.
     *
     * <p>A paragraph that declares nothing for itself has properties opened for it, keeping with what
     * follows being one of the things a paragraph may declare.
     *
     * @param paragraph the paragraph to keep
     * @return the paragraph, kept with the next one once
     */
    public static String keptWithNext(String paragraph) {
        if (paragraph.contains(KEPT)) {
            return paragraph;
        }
        int start = paragraph.indexOf('>') + 1;
        return in(paragraph).isPresent() ? opening(paragraph, KEEP_NEXT)
            : paragraph.substring(0, start) + "<w:pPr>" + KEEP_NEXT + "</w:pPr>" + paragraph.substring(start);
    }

    /**
     * Writes one property into a paragraph, as early as a word processor takes it.
     *
     * <p>The style of a paragraph opens its properties, so a property that may stand anywhere else
     * goes directly after the style where one is named and directly after the opening tag otherwise.
     *
     * @param paragraph the paragraph to write into
     * @param written   the property to write
     * @return the paragraph carrying the property
     */
    public static String opening(String paragraph, String written) {
        Matcher declared = DECLARED.matcher(paragraph);
        if (!declared.find()) {
            return paragraph;
        }
        Matcher style = STYLE.matcher(declared.group(1));
        int at = style.find() ? declared.start(1) + style.end() : declared.start(1);
        return paragraph.substring(0, at) + written + paragraph.substring(at);
    }
}
