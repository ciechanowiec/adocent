package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.picture.Density;
import eu.ciechanowiec.adocent.picture.PictureSize;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * A picture is drawn at the size the document states, or at its own, and never wider than the text.
 */
class PictureExtentTest {

    private static final PictureSize DENSE = new PictureSize(600, 200, new Density(143, 143));

    private static final PictureSize WIDE = new PictureSize(600, 200, Density.UNSTATED);

    private static final PictureExtent OWN = new PictureExtent(3_836_643, 1_278_881);

    private static final PictureExtent TEXT = new PictureExtent(5_334_000, 1_778_000);

    private static final PictureExtent THREE_INCHES = new PictureExtent(2_743_200, 914_400);

    private static final PictureExtent SQUARE = new PictureExtent(1_828_800, 1_828_800);

    private static final PictureExtent CENTIMETRES = new PictureExtent(3_599_999, 1_199_999);

    private static final PictureExtent PIXELS = new PictureExtent(1_905_000, 635_000);

    private static final PictureExtent EIGHTH = new PictureExtent(666_540, 222_179);

    private static final PictureExtent TWENTY_NINE = new PictureExtent(1_546_860, 515_620);

    private static final PictureExtent THREE_HUNDRED_PIXELS = new PictureExtent(2_857_500, 952_500);

    private static final PictureExtent NARROWER_TEXT = new PictureExtent(5_956_300, 1_985_433);

    private static final TextWidth NARROWER = new TextWidth(469);

    @Test
    void drawsAPictureAtItsOwnSizeByItsDensityRoundedDown() {
        assertEquals(OWN, extent(DENSE, "", ""));
    }

    @Test
    void narrowsAPictureWiderThanTheTextToItsWidthKeepingItsProportions() {
        assertEquals(TEXT, extent(WIDE, "", ""));
        assertEquals(TEXT, extent(DENSE, "", "200"));
        assertEquals(NARROWER_TEXT, PictureExtent.of(WIDE, stated("", ""), NARROWER));
    }

    @Test
    void drawsAPictureAtTheWidthOrHeightStatedKeepingTheProportionsOfItsPixels() {
        assertEquals(THREE_INCHES, extent(DENSE, "3in", ""));
        assertEquals(THREE_INCHES, extent(DENSE, "", "1in"));
        assertEquals(SQUARE, extent(DENSE, "2in", "2in"));
        assertEquals(CENTIMETRES, extent(DENSE, "10cm", ""));
        assertEquals(PIXELS, extent(DENSE, "200.9", ""));
    }

    @Test
    void narrowsAPictureToThePercentageOfTheTextStatedForItsWidthOnlyWhereItIsWider() {
        assertEquals(EIGHTH, extent(DENSE, "12.5%", ""));
        assertEquals(TWENTY_NINE, extent(DENSE, "29%", ""));
        assertEquals(OWN, extent(DENSE, "99%", ""));
    }

    @Test
    void readsNoPercentageStatedForTheHeight() {
        assertEquals(THREE_HUNDRED_PIXELS, extent(DENSE, "300px", "50%"));
        assertEquals(OWN, extent(DENSE, "", "50%"));
    }

    @Test
    void readsAStatedSizeThatIsNoLengthAsUnstated() {
        assertEquals(OWN, extent(DENSE, "-5", "2 in"));
        assertEquals(OWN, extent(DENSE, "3IN", ".5in"));
    }

    private static PictureExtent extent(PictureSize size, String width, String height) {
        return PictureExtent.of(size, stated(width, height), TextWidth.UNSET);
    }

    private static StatedSize stated(String width, String height) {
        return StatedSize.of(
            Optional.of(width).filter(value -> !value.isEmpty()), Optional.of(height).filter(value -> !value.isEmpty())
        );
    }
}
