package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import org.apache.fontbox.FontBoxFont;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.font.CIDFontMapping;
import org.apache.pdfbox.pdmodel.font.FontMapper;
import org.apache.pdfbox.pdmodel.font.FontMapping;
import org.apache.pdfbox.pdmodel.font.PDCIDSystemInfo;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.jspecify.annotations.Nullable;

/**
 * The font a PDF is drawn and measured with wherever it names a font it does not embed: the one font
 * the PDF library carries.
 *
 * <p>A PDF may name a font it leaves out. The library then looks for that font among the fonts
 * installed on the machine, and to find them reads every font file in the font folders of the system
 * and of the account, and keeps what it read in a file in the home directory. The installed fonts
 * differ from one machine to another and from those of the runtime image, so the pages a run renders,
 * and the text it recognizes in them, would differ with the machine, and the run would read files of
 * the account outside the repository. Every font a PDF leaves out is therefore drawn with Liberation
 * Sans, which the library carries for a font it finds nowhere and falls back to on a machine with no
 * fonts installed, and the library never looks at the installed fonts.
 *
 * <p>The font is read once, and a mapping says it stands in for the font named, which is what lets
 * the library measure the glyphs by the widths the PDF states where it states them.
 */
final class CarriedFontMapper implements FontMapper {

    private static final String CARRIED = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    private static final boolean STANDS_IN = true;

    private final TrueTypeFont font;

    /**
     * Reads the font the library carries.
     *
     * @throws FailedRunException when the library does not carry the font or it cannot be read
     */
    CarriedFontMapper() {
        this.font = read(new CarriedResource(CARRIED).bytes());
    }

    @Override
    public FontMapping<TrueTypeFont> getTrueTypeFont(String name, @Nullable PDFontDescriptor descriptor) {
        return new FontMapping<>(this.font, STANDS_IN);
    }

    @Override
    public FontMapping<FontBoxFont> getFontBoxFont(String name, @Nullable PDFontDescriptor descriptor) {
        return new FontMapping<>(this.font, STANDS_IN);
    }

    /*
     * The carried font is no font of character identifiers, so it stands in for one as the font the
     * glyphs are drawn with, which is what the library does with its own fallback.
     */
    @Override
    public CIDFontMapping getCIDFont(
        String name, @Nullable PDFontDescriptor descriptor, @Nullable PDCIDSystemInfo system
    ) {
        return new CIDFontMapping(null, this.font, STANDS_IN);
    }

    /**
     * Reads a TrueType font.
     *
     * @param bytes the bytes of the font
     * @return the font
     * @throws FailedRunException when the bytes hold no font the library can read
     */
    static TrueTypeFont read(byte[] bytes) {
        try {
            return new TTFParser().parse(new RandomAccessReadBuffer(bytes));
        } catch (IOException exception) {
            throw new FailedRunException("The font the PDF library carries could not be read", exception);
        }
    }
}
