package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.picture.PictureLength;
import eu.ciechanowiec.adocent.picture.PictureSize;
import java.util.Optional;

/**
 * The size a picture is drawn at, in English metric units.
 *
 * <p>A picture is drawn at the width and the height the document states for it, and where it states
 * one of them alone, at the other one that keeps the proportions of its pixels. Where it states
 * neither, the picture is drawn at its own size, by the density of its pixels. A picture wider than
 * the text, or than the percentage of the width of the text the document states for it, is narrowed
 * to that width and keeps its proportions, and a percentage stated for its height is not read. Every
 * size is rounded down to a whole unit.
 *
 * @param width  the width
 * @param height the height
 */
public record PictureExtent(long width, long height) {

    private static final double UNITS = 12_700;

    private static final double PERCENT = 100;

    /**
     * Gives the size a picture is drawn at.
     *
     * @param size   the size of the picture
     * @param stated the width and the height the document states for it
     * @param text   the width of the text
     * @return the size it is drawn at
     */
    static PictureExtent of(PictureSize size, StatedSize stated, TextWidth text) {
        Optional<Double> width = stated.width().filter(length -> !length.relative()).map(PictureLength::points);
        Optional<Double> height = stated.height().filter(length -> !length.relative()).map(PictureLength::points);
        double across = width.orElseGet(() -> height.map(down -> down * size.ratio()).orElse(size.horizontalPoints()));
        double down = height.orElseGet(() -> width.map(wide -> wide / size.ratio()).orElse(size.verticalPoints()));
        long widest = stated.width().filter(PictureLength::relative)
            .map(share -> text.points() * (long) Math.floor(share.amount() * UNITS / PERCENT))
            .orElse(text.points() * (long) UNITS);
        return fitted(across * UNITS, down * UNITS, widest);
    }

    private static PictureExtent fitted(double width, double height, long widest) {
        return width > widest ? new PictureExtent(widest, (long) Math.floor(widest / width * height))
            : new PictureExtent((long) Math.floor(width), (long) Math.floor(height));
    }
}
