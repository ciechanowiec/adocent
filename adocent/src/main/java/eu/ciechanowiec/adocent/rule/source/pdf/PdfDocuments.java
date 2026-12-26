package eu.ciechanowiec.adocent.rule.source.pdf;

import java.io.IOException;
import java.nio.file.Path;
import lombok.experimental.UtilityClass;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.FontMapper;
import org.apache.pdfbox.pdmodel.font.FontMappers;

/**
 * Opens an archived PDF, the one way a run opens one.
 *
 * <p>The PDF library chooses the fonts it draws a PDF with once per process, on the first font it
 * needs. Every PDF is opened here, so the library is handed {@link CarriedFontMapper} before it can
 * need any font, and never looks at the fonts installed on the machine.
 */
@UtilityClass
public final class PdfDocuments {

    private static final FontMapper FONTS = installed();

    /**
     * Opens a PDF.
     *
     * @param file the PDF
     * @return the document, which the caller closes
     * @throws IOException when the file is not a PDF the library can open
     */
    public static PDDocument opened(Path file) throws IOException {
        return Loader.loadPDF(file.toFile());
    }

    /**
     * Gives the font mapper the library was handed.
     *
     * @return the mapper
     */
    static FontMapper fonts() {
        return FONTS;
    }

    private static FontMapper installed() {
        FontMapper fonts = new CarriedFontMapper();
        FontMappers.set(fonts);
        return fonts;
    }
}
