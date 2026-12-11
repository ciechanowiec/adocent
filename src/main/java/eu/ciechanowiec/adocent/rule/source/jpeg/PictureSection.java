package eu.ciechanowiec.adocent.rule.source.jpeg;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.util.stream.IntStream;

/**
 * A part of a picture, taking every pixel of it or only every second, third or further one across and
 * down, which is how a reader of pictures is asked for less than the whole picture.
 *
 * @param region the part of the picture, within it
 * @param across how many pixels across each pixel taken stands for
 * @param down   how many pixels down each pixel taken stands for
 */
record PictureSection(Rectangle region, int across, int down) {

    PictureSection {
        region = new Rectangle(region);
    }

    /**
     * Cuts the part out of a picture, answering the picture itself when the part is all of it.
     *
     * @param picture the picture
     * @return the part, in the colour model of the picture
     */
    BufferedImage of(BufferedImage picture) {
        boolean whole = this.region().equals(new Rectangle(picture.getWidth(), picture.getHeight()));
        return whole && this.across() == 1 && this.down() == 1 ? picture : this.cut(picture);
    }

    private BufferedImage cut(BufferedImage picture) {
        int width = Math.ceilDiv(this.region().width, this.across());
        int height = Math.ceilDiv(this.region().height, this.down());
        Raster source = picture.getRaster();
        WritableRaster target = source.createCompatibleWritableRaster(width, height);
        IntStream.range(0, width * height).forEach(at -> this.copied(source, target, at % width, at / width));
        return new BufferedImage(picture.getColorModel(), target, picture.isAlphaPremultiplied(), null);
    }

    private void copied(Raster source, WritableRaster target, int column, int row) {
        int[] pixel = new int[source.getNumBands()];
        int left = this.region().x + column * this.across();
        target.setPixel(column, row, source.getPixel(left, this.region().y + row * this.down(), pixel));
    }
}
