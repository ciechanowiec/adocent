package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.EmbeddedPngs.ByKind;
import eu.ciechanowiec.adocent.convert.EmbeddedPngs.EmbeddedPicture;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

/**
 * PNG pictures embedded with the pixel data their files store, compared with the samples they were
 * drawn from.
 *
 * <p>A picture without transparency in its pixels reaches the PDF as the pixel data its file stores,
 * and the backend holds no inflated copy of it. A picture whose transparency is in its pixels is split
 * into colors and a mask as before. Every picture decodes to the samples it was drawn from either way.
 */
class StoredPngDataTest {

    @Test
    void drawsEveryKindOfPictureWithTheColorTypeItStandsFor(@TempDir Path root) {
        assertEach(
            Arrays.stream(PngKind.values()), kind -> assertEquals(
                kind.colorType(), kind.writtenTo(root).colorType(), kind.name()
            )
        );
    }

    @Test
    void embedsThePixelDataAPictureWithoutTransparentPixelsStores(@TempDir Path root) {
        ByKind<EmbeddedPicture> pictures = new EmbeddedPngs(root).rendered();
        assertEach(
            unsplit(), kind -> assertEquals(
                stored(kind, root), pictures.of(kind).stored(), kind.name()
            )
        );
    }

    @Test
    void splitsAPictureWithTransparentPixelsIntoColorsAndAMask(@TempDir Path root) {
        ByKind<EmbeddedPicture> pictures = new EmbeddedPngs(root).rendered();
        assertEach(
            split(), kind -> assertNotEquals(
                stored(kind, root), pictures.of(kind).stored(), kind.name()
            )
        );
        assertEach(split(), kind -> assertNotEquals("", pictures.of(kind).mask(), kind.name()));
    }

    /*
     * The mask of a palette with transparent entries is left out. The backend reads the opacity of each
     * pixel from its palette entry before it undoes the filter of its row, so its mask matches the
     * picture only in rows saved without a filter, whatever this change does.
     */
    @Test
    void decodesTheMaskOfAnAlphaChannelToTheOpacityItWasDrawnWith(@TempDir Path root) {
        ByKind<EmbeddedPicture> pictures = new EmbeddedPngs(root).rendered();
        assertEach(
            split().filter(kind -> kind != PngKind.TRANSLUCENT_PALETTE), kind -> assertEquals(
                EmbeddedPngs.hex(kind.maskSamples()), pictures.of(kind).mask(), kind.name()
            )
        );
    }

    @Test
    void decodesEveryPictureToTheSamplesItWasDrawnFrom(@TempDir Path root) {
        ByKind<EmbeddedPicture> pictures = new EmbeddedPngs(root).rendered();
        assertEquals(PngKind.values().length, pictures.read().size(), pictures.read().keySet().toString());
        assertEach(
            Arrays.stream(PngKind.values()), kind -> assertEquals(
                EmbeddedPngs.hex(kind.colorSamples()), pictures.of(kind).decoded(), kind.name()
            )
        );
        assertEach(unsplit(), kind -> assertEquals("", pictures.of(kind).mask(), kind.name()));
    }

    @Test
    void masksOnlyTheTransparentColorOfAColorKeyedPicture(@TempDir Path root) {
        ByKind<EmbeddedPicture> pictures = new EmbeddedPngs(root).rendered();
        List<Integer> range = IntStream.of(PngKind.COLOR_KEY.keyRange()).boxed().toList();
        assertEquals(range.toString(), pictures.of(PngKind.COLOR_KEY).key());
        assertEquals("", pictures.of(PngKind.COLOR).key());
    }

    @Test
    void holdsThePixelDataAPictureWithoutTransparentPixelsStores(@TempDir Path root) {
        ByKind<Long> held = new EmbeddedPngs(root).held();
        assertEach(
            unsplit(), kind -> assertEquals(
                kind.writtenTo(root).storedPixelData().length, held.of(kind), kind.name()
            )
        );
    }

    /*
     * A picture saved without compression stores its rows in more bytes than they take inflated, so a
     * split picture holding its inflated rows holds fewer bytes than its file stores.
     */
    @Test
    void holdsTheInflatedRowsOfAPictureWithTransparentPixels(@TempDir Path root) {
        ByKind<Long> held = new EmbeddedPngs(root).held();
        assertEach(
            split(), kind -> assertTrue(
                held.of(kind) < kind.writtenTo(root).storedPixelData().length, kind.name()
            )
        );
    }

    private static Stream<PngKind> unsplit() {
        return Arrays.stream(PngKind.values()).filter(kind -> !kind.split());
    }

    private static Stream<PngKind> split() {
        return Arrays.stream(PngKind.values()).filter(PngKind::split);
    }

    private static String stored(PngKind kind, Path root) {
        return EmbeddedPngs.hex(kind.writtenTo(root).storedPixelData());
    }

    private static void assertEach(Stream<PngKind> kinds, Consumer<PngKind> assertion) {
        assertAll(kinds.map(kind -> (Executable) () -> assertion.accept(kind)));
    }
}
