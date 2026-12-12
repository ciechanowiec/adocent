package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * The footnotes and the comments parts of a converted document.
 *
 * <p>The footnotes open with the two separators a word processor draws above the notes of a page,
 * followed by every note of the document in the order of their numbers. No comments are written, so
 * the comments part is empty.
 */
@UtilityClass
public final class NotePart {

    private static final String SEPARATORS = "<w:footnote w:type=\"continuationSeparator\" w:id=\"0\">"
        + "<w:p><w:r><w:continuationSeparator /></w:r></w:p></w:footnote>"
        + "<w:footnote w:type=\"separator\" w:id=\"-1\"><w:p><w:r><w:separator /></w:r></w:p></w:footnote>";

    /**
     * Writes the footnotes part.
     *
     * @param notes the notes of the document, in the order of their numbers
     * @return its markup
     */
    public static String footnotes(List<String> notes) {
        return WordNamespaces.DECLARATION + WordNamespaces.contentOpening("w:footnotes") + ">" + SEPARATORS
            + String.join("", notes) + "</w:footnotes>";
    }

    /**
     * Writes the comments part.
     *
     * @return its markup
     */
    public static String comments() {
        return WordNamespaces.DECLARATION + WordNamespaces.contentOpening("w:comments") + " />";
    }
}
