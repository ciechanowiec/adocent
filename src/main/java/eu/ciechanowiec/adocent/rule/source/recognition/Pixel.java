package eu.ciechanowiec.adocent.rule.source.recognition;

/**
 * The three colour channels of one pixel.
 *
 * @param red   the red channel, from zero to two hundred and fifty-five
 * @param green the green channel, from zero to two hundred and fifty-five
 * @param blue  the blue channel, from zero to two hundred and fifty-five
 */
record Pixel(int red, int green, int blue) {

    private static final int CHANNEL = 0xFF;

    private static final int RED_SHIFT = 16;

    private static final int GREEN_SHIFT = 8;

    /**
     * Unpacks a pixel.
     *
     * @param rgb the pixel as a picture packs it, red in the highest of three bytes
     * @return the channels
     */
    static Pixel of(int rgb) {
        return new Pixel((rgb >> RED_SHIFT) & CHANNEL, (rgb >> GREEN_SHIFT) & CHANNEL, rgb & CHANNEL);
    }
}
