package eu.ciechanowiec.adocent.rule.source.recognition;

import java.awt.image.BufferedImage;

/**
 * One line of text cut out of its picture for the reader.
 *
 * <p>A line the reader reads runs left to right. A box much higher than it is wide holds a line
 * set from top to bottom, and it is turned a quarter turn to the left so the reader reads it as it
 * reads every other line.
 *
 * @param picture the picture the line lies on
 * @param box     the place of the line on the resampled copy the detector read
 */
record LineCrop(NormalizedPicture picture, TextBox box) {

    private static final double UPRIGHT_RATIO = 1.5;

    /**
     * Cuts the line out.
     *
     * @return the line, left to right
     */
    BufferedImage cropped() {
        TextBox placed = this.picture().onSource(this.box());
        BufferedImage cut = new BufferedImage(placed.width(), placed.height(), BufferedImage.TYPE_INT_RGB);
        for (int at = 0; at < placed.width() * placed.height(); at += 1) {
            int column = at % placed.width();
            int row = at / placed.width();
            cut.setRGB(column, row, this.picture().source().getRGB(placed.left() + column, placed.top() + row));
        }
        return cut.getHeight() / (double) cut.getWidth() >= UPRIGHT_RATIO ? turned(cut) : cut;
    }

    /*
     * A quarter turn to the left: the top row of the line becomes its left column.
     */
    private static BufferedImage turned(BufferedImage cut) {
        BufferedImage turned = new BufferedImage(cut.getHeight(), cut.getWidth(), BufferedImage.TYPE_INT_RGB);
        for (int at = 0; at < turned.getWidth() * turned.getHeight(); at += 1) {
            int column = at % turned.getWidth();
            int row = at / turned.getWidth();
            turned.setRGB(column, row, cut.getRGB(cut.getWidth() - 1 - row, column));
        }
        return turned;
    }
}
