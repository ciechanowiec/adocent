package eu.ciechanowiec.adocent.convert.docx.code;

/**
 * A fixed ASCII advance and its size, independent of the exporting host's installed fonts.
 *
 * @param name       the requested face, retained to distinguish mixed fonts with equal advances
 * @param halfPoints the font size in half points
 * @param advance    the width of one character in thousandths of an em
 */
record CodeFont(String name, int halfPoints, int advance) {

    private static final int EM_UNITS = 1000;

    private static final int TWIPS_PER_HALF_POINT = 10;

    /**
     * Finds the largest half-point size within the available width, never enlarging the block.
     *
     * @param width   the available width in twentieths of a point
     * @param columns the longest line's character count
     * @return the fitting size in half points
     */
    int fitted(int width, int columns) {
        long room = (long) width * EM_UNITS;
        long line = (long) columns * this.advance() * TWIPS_PER_HALF_POINT;
        return Math.toIntExact(Math.min(this.halfPoints(), room / line));
    }
}
