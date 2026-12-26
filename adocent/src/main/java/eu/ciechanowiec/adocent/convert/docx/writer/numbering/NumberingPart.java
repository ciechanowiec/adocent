package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * The numbering definitions of a converted document.
 *
 * <p>Every document carries one list without a visible marker, number one thousand, whose nine
 * levels indent by half an inch each and hang by a quarter. A paragraph continuing a list item is
 * numbered by it, so its text lines up with the item without a marker of its own. The definitions of
 * the lists of the document follow it, and the numbering of each list follows the numbering of the
 * list without a visible marker. The numbering definitions of the reference document are not carried.
 */
@UtilityClass
public final class NumberingPart {

    /**
     * The number of the list without a visible marker.
     */
    public static final int UNMARKED = 1000;

    private static final String DEFINITION = "990";

    /**
     * Writes the numbering part.
     *
     * @param lists the lists of the document
     * @return its markup
     */
    public static String markup(ListNumbers lists) {
        String unmarked = NumberingDefinition.markup(
            DEFINITION, level -> new MarkerLevel(level, Optional.empty(), "bullet", " ", Optional.empty())
        );
        return WordNamespaces.DECLARATION + "<w:numbering xmlns:w=\"" + WordNamespaces.MAIN + "\""
            + " xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\">" + unmarked + lists.definitions()
            + "<w:num w:numId=\"%d\"><w:abstractNumId w:val=\"%s\" /></w:num>".formatted(UNMARKED, DEFINITION)
            + lists.instances() + "</w:numbering>";
    }
}
