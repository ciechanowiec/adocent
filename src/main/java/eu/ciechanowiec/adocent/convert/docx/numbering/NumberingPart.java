package eu.ciechanowiec.adocent.convert.docx.numbering;

import lombok.experimental.UtilityClass;

/**
 * The numbering part of a converted DOCX, named as the part it is.
 *
 * <p>Two of the definitions adocent writes are written into a part that may carry no definition at
 * all, and a part that carries none has no place among them to write one at. Both write in the same
 * place instead, which is directly inside the element that opens the part.
 */
@UtilityClass
public final class NumberingPart {

    private static final String NAME = "word/numbering.xml";

    private static final String ROOT = "<w:numbering";

    /**
     * Names the numbering part.
     *
     * @return the name the archive gives it
     */
    public static String name() {
        return NAME;
    }

    /**
     * Writes markup directly inside the element that opens the part.
     *
     * @param xml     the part to write into
     * @param written the markup to write
     * @return the part, written into
     */
    static String opening(String xml, String written) {
        int opened = xml.indexOf('>', xml.indexOf(ROOT)) + 1;
        return xml.substring(0, opened) + written + xml.substring(opened);
    }
}
