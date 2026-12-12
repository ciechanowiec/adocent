package eu.ciechanowiec.adocent.convert.docx;

import lombok.experimental.UtilityClass;

/**
 * The private bookmarks a DOCX conversion writes into its DocBook to find a place again in what the
 * DOCX writer wrote.
 *
 * <p>A bookmark is named from a stem the document does not already say, so that marking a place
 * introduces no second meaning for a name the author wrote. A marker that stands for a place between
 * blocks is a paragraph holding nothing but its bookmark, which the writer carries through as an
 * empty paragraph.
 */
@UtilityClass
final class DocbookMarkers {

    /**
     * Lengthens a stem until the document does not say it.
     *
     * @param text the document the stem is to be unique in
     * @param stem the stem to start from
     * @return the stem, lengthened as far as needed
     */
    static String unsaid(String text, String stem) {
        StringBuilder unsaid = new StringBuilder(stem);
        while (text.contains(unsaid)) {
            unsaid.append('x');
        }
        return unsaid.toString();
    }

    /**
     * Writes a marker that stands between blocks.
     *
     * @param identity the name of the bookmark
     * @return a paragraph holding nothing but the bookmark
     */
    static String paragraph(String identity) {
        return "<simpara><anchor xml:id=\"" + identity + "\"/></simpara>";
    }
}
