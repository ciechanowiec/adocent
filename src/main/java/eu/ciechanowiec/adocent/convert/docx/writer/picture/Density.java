package eu.ciechanowiec.adocent.convert.docx.writer.picture;

/**
 * How densely the pixels of a picture are set, in whole pixels to the inch.
 *
 * @param horizontal the pixels to the inch across
 * @param vertical   the pixels to the inch down
 */
record Density(int horizontal, int vertical) {

    /**
     * The density of a picture that states none.
     */
    static final Density UNSTATED = new Density(72, 72);

    /**
     * The density a vector picture is measured at, whose lengths count pixels of a screen.
     */
    static final Density SCREEN = new Density(96, 96);
}
