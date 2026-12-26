package eu.ciechanowiec.adocent.rule.source.recognition;

/**
 * One line of text on a picture, with the place it was read at.
 *
 * @param box  the place of the line
 * @param text the recognized text of the line
 */
record ReadLine(TextBox box, String text) {

    /**
     * Tells whether nothing was recognized at the place.
     *
     * @return whether the text holds nothing but white space
     */
    boolean blank() {
        return this.text().isBlank();
    }
}
