package eu.ciechanowiec.adocent.convert;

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
final class ParagraphProperties {

    private static final Pattern DECLARED = Pattern.compile(
        "(?U)<w:pPr\\b[^>]*>(.*?)</w:pPr>", Pattern.DOTALL
    );

    private static final Pattern STYLE = Pattern.compile("(?U)<w:pStyle\\b[^>]*/>");

    /**
     * Reads what a paragraph declares for itself.
     *
     * @param paragraph the paragraph to read
     * @return what stands between its property tags, or nothing where it declares nothing
     */
    static Optional<String> in(String paragraph) {
        Matcher declared = DECLARED.matcher(paragraph);
        return declared.find() ? Optional.of(declared.group(1)) : Optional.empty();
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
    static String opening(String paragraph, String written) {
        Matcher declared = DECLARED.matcher(paragraph);
        if (!declared.find()) {
            return paragraph;
        }
        Matcher style = STYLE.matcher(declared.group(1));
        int at = style.find() ? declared.start(1) + style.end() : declared.start(1);
        return paragraph.substring(0, at) + written + paragraph.substring(at);
    }
}
