package eu.ciechanowiec.adocent.convert.docx;

/**
 * One picture embedded in a converted document, under the relationship the document reaches it by.
 *
 * <p>The part carrying the picture is named after its relationship and the kind of the picture.
 *
 * @param number the number of the relationship
 * @param format the kind of the picture
 * @param size   the size of the picture
 */
record Medium(int number, PictureFormat format, PictureSize size) {

    /**
     * Names the part carrying the picture, relative to the document part.
     *
     * @return the name of the part
     */
    String target() {
        return "media/rId%d.%s".formatted(this.number(), this.format().extension());
    }

    /**
     * Writes the relationship of the document to the picture.
     *
     * @return the markup of the relationship
     */
    String relationship() {
        return "<Relationship Type=\"%s/image\" Id=\"rId%d\" Target=\"%s\" />"
            .formatted(WordNamespaces.RELATIONSHIP_TYPES, this.number(), this.target());
    }
}
