package eu.ciechanowiec.adocent.convert.docx.wordml;

import lombok.experimental.UtilityClass;

/**
 * The page a converted DOCX is written onto, and the room a line of it has.
 *
 * <p>The reference document carries no page size of its own, so a word processor falls back to
 * whatever its own installation calls usual, which is one paper size in one part of the world and
 * another elsewhere. Pinning the page makes a rendering read the same everywhere, and pinning it is
 * what tells everything measured against the page how much room there is.
 *
 * <p>The unit of a page is the twentieth of a typographic point, of which an inch holds one thousand
 * four hundred and forty. A drawing is measured in a smaller unit again, of which an inch holds nine
 * hundred fourteen thousand four hundred, so one unit of a page is six hundred thirty five of them.
 */
@UtilityClass
public final class PageArea {

    private static final int WIDTH = 11_906;

    private static final int HEIGHT = 16_838;

    private static final int MARGIN = 1440;

    private static final int DRAWN = 914_400 / MARGIN;

    /**
     * Names the room one line of body text has across the page.
     *
     * @return the width between the margins
     */
    public static int usable() {
        return WIDTH - 2 * MARGIN;
    }

    /**
     * Restates a width of the page in the unit a drawing is measured in.
     *
     * @param width the width to restate
     * @return the same width, as a drawing measures it
     */
    public static int drawn(int width) {
        return width * DRAWN;
    }

    /**
     * Names the size of the page.
     *
     * @return the size a section declares
     */
    public static String size() {
        return "<w:pgSz w:w=\"" + WIDTH + "\" w:h=\"" + HEIGHT + "\" />";
    }

    /**
     * Names the margins of the page.
     *
     * @return the margins a section declares
     */
    public static String margins() {
        return "<w:pgMar w:top=\"" + MARGIN + "\" w:right=\"" + MARGIN + "\" w:bottom=\"" + MARGIN
            + "\" w:left=\"" + MARGIN + "\" w:header=\"720\" w:footer=\"720\" w:gutter=\"0\" />";
    }
}
