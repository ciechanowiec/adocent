package eu.ciechanowiec.adocent.picture;

/**
 * How densely the pixels of a picture are set, in whole pixels to the inch.
 *
 * @param horizontal the pixels to the inch across
 * @param vertical   the pixels to the inch down
 */
public record Density(int horizontal, int vertical) {

    /**
     * The density of a picture that states none.
     */
    public static final Density UNSTATED = new Density(72, 72);

    /**
     * The density a vector picture is measured at, whose lengths count pixels of a screen.
     */
    public static final Density SCREEN = new Density(96, 96);
}
