package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * A PDF text layer read with word geometry, preserving page boundaries and raised characters.
 *
 * <p>The layer is read inside the process by a library the build pins, so the same archive yields the same
 * text wherever adocent runs. A file that is not a PDF, that is damaged beyond repair, or that opens only with
 * a password yields no text, which the rules report as a source they cannot read.
 *
 * @param file the archived PDF
 */
record PdfText(Path file) {

    /**
     * Reads the text layer without flattening superscripts into ordinary digits.
     *
     * @return the text, a line feed ending each line and a form feed each page, or nothing when the file
     *         holds no text layer or cannot be read
     */
    Optional<String> read() {
        try (PDDocument document = Loader.loadPDF(this.file().toFile())) {
            PdfLayer layer = new PdfLayer();
            layer.getText(document);
            return Optional.of(layer.text()).filter(text -> !text.isBlank());
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
