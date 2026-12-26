package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.picture.PictureSize;

/**
 * One picture embedded in a converted document, under the relationship the document reaches it by.
 *
 * <p>The part carrying the picture is named after its relationship and the kind of the picture.
 *
 * @param number the number of the relationship
 * @param format the kind of the picture
 * @param size   the size of the picture
 */
public record Medium(int number, PictureFormat format, PictureSize size) {

    /**
     * Gives the size the picture is drawn at.
     *
     * @param stated the width and the height the document states for it
     * @param text   the width of the text
     * @return the size it is drawn at
     */
    public PictureExtent extent(StatedSize stated, TextWidth text) {
        return PictureExtent.of(this.size(), stated, text);
    }

    /**
     * Names the part carrying the picture, relative to the document part.
     *
     * @return the name of the part
     */
    String target() {
        return "media/rId%d.%s".formatted(this.number(), this.format().extension());
    }

    /**
     * Tells whether a part draws the picture, which it does by the number of its relationship.
     *
     * @param part the markup of the part
     * @return whether the part draws the picture
     */
    boolean drawnIn(String part) {
        return part.contains("r:embed=\"rId%d\"".formatted(this.number()));
    }

    /**
     * Writes the relationship of a part to the picture.
     *
     * @return the markup of the relationship
     */
    String relationship() {
        return "<Relationship Type=\"%s/image\" Id=\"rId%d\" Target=\"%s\" />"
            .formatted(WordNamespaces.RELATIONSHIP_TYPES, this.number(), this.target());
    }
}
