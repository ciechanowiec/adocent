package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * Whether this process can decode a picture stored as JPEG 2000, which is how many digitized books store
 * the pictures of their pages.
 *
 * <p>The picture is decoded by an {@link ImageIO} plugin that calls the OpenJPEG library of the system. Where the
 * library is missing no reader of the format can be made, and a page drawing such a picture renders as
 * nothing, which recognition would read as a page without wording. A document holding such a picture is
 * therefore not rendered there at all, and the run stops with what it needs instead, because a missing
 * library says something about the system rather than about the source.
 *
 * <p>A document is taken to hold such a picture when any of its objects is stored as JPEG 2000, drawn or
 * not, which reads no page and decodes no picture to find out.
 *
 * @param decodable whether a reader of the format can be made in this process
 */
record Jpeg2000Decoding(boolean decodable) {

    private static final String FORMAT = "JPEG2000";

    /**
     * Asks the runtime for a reader of the format. A plugin whose library cannot be loaded yields no
     * reader, and the runtime then forgets the plugin.
     *
     * @return what this process can decode
     */
    static Jpeg2000Decoding installed() {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(FORMAT);
        boolean found = false;
        while (!found && readers.hasNext()) {
            Optional<ImageReader> reader = Optional.ofNullable(readers.next());
            reader.ifPresent(ImageReader::dispose);
            found = reader.isPresent();
        }
        return new Jpeg2000Decoding(found);
    }

    /**
     * Stops the run when a document holds a picture this process cannot decode.
     *
     * @param document the loaded document
     * @param file     the archived document, named in what the run stops with
     * @throws FailedRunException when the document holds a picture stored as JPEG 2000 and no reader of
     *                            the format can be made
     */
    void check(PDDocument document, Path file) {
        if (!this.decodable() && held(document)) {
            throw new FailedRunException(
                "Reading the scanned pages of %s needs the OpenJPEG library (libopenjp2), which could not be loaded"
                    .formatted(file)
            );
        }
    }

    /**
     * Says whether any object of a document is stored as JPEG 2000.
     *
     * @param document the loaded document
     * @return whether one is
     */
    static boolean held(PDDocument document) {
        return document.getDocument()
            .getXrefTable()
            .keySet()
            .stream()
            .map(key -> document.getDocument().getObjectFromPool(key).getObject())
            .anyMatch(Jpeg2000Decoding::stored);
    }

    private static boolean stored(COSBase object) {
        return object instanceof COSStream stream && filters(stream).contains(COSName.JPX_DECODE);
    }

    /*
     * A stream names no filter, one filter, or an array of them applied in turn.
     */
    private static List<COSBase> filters(COSStream stream) {
        return Optional.ofNullable(stream.getFilters()).map(Jpeg2000Decoding::named).orElseGet(List::of);
    }

    private static List<COSBase> named(COSBase filters) {
        return filters instanceof COSArray array ? List.copyOf(array.toList()) : List.of(filters);
    }
}
