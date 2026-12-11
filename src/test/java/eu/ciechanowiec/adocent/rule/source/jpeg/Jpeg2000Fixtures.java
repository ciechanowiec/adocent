package eu.ciechanowiec.adocent.rule.source.jpeg;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * The pictures stored as JPEG 2000 in the PDFs the decoder tests read, taken out as the bytes the PDF
 * stores them in, which is what a reader of pictures is handed.
 */
@UtilityClass
public final class Jpeg2000Fixtures {

    private static final Path FIXTURES = Path.of("src", "test", "resources", "jpeg2000");

    /**
     * Gives the one picture a fixture of the decoder tests stores.
     *
     * @param fixture the name of the fixture PDF
     * @return the bytes of its picture
     */
    @SneakyThrows
    public static byte[] stored(String fixture) {
        try (PDDocument document = Loader.loadPDF(FIXTURES.resolve(fixture).toFile())) {
            return raw(pictures(document).getFirst());
        }
    }

    /**
     * Gives the streams of a document stored as JPEG 2000.
     *
     * @param document the loaded document
     * @return the streams
     */
    static List<COSStream> pictures(PDDocument document) {
        return document.getDocument()
            .getXrefTable()
            .keySet()
            .stream()
            .map(key -> document.getDocument().getObjectFromPool(key).getObject())
            .flatMap(object -> object instanceof COSStream stream ? Stream.of(stream) : Stream.empty())
            .filter(stream -> COSName.JPX_DECODE.equals(stream.getFilters()))
            .toList();
    }

    /**
     * Gives the bytes a stream stores, before any filter reads them.
     *
     * @param picture the stream
     * @return its bytes
     */
    @SneakyThrows
    static byte[] raw(COSStream picture) {
        try (InputStream stream = picture.createRawInputStream()) {
            return stream.readAllBytes();
        }
    }
}
