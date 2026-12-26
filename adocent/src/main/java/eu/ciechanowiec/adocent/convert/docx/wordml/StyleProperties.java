package eu.ciechanowiec.adocent.convert.docx.wordml;

import lombok.experimental.UtilityClass;

/**
 * The paragraph properties of one style, opened again so that more can be written into them.
 *
 * <p>Two of the style corrections write into properties a style already declares, and a property
 * written into a block of them belongs at the end of it rather than anywhere inside. Both therefore
 * need the block without the element that closes it, and the last such element is the one that closes
 * the block rather than anything the block itself carries.
 */
@UtilityClass
public final class StyleProperties {

    private static final String CLOSING = "</w:pPr>";

    /**
     * Gives one block of paragraph properties with the element that closes it dropped.
     *
     * @param properties the block
     * @return the block, still open
     */
    public static String closing(String properties) {
        int last = properties.lastIndexOf(CLOSING);
        return last < 0 ? properties : properties.substring(0, last);
    }
}
