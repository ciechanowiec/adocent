package eu.ciechanowiec.adocent.convert;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;

/**
 * One stream of a PDF, deflated again at the strongest level when nothing is lost by it.
 *
 * <p>A stream is decoded and deflated again only when every filter it is encoded with is a general one,
 * made to compress any data rather than one kind of it: Flate, LZW, ASCII85 and ASCIIHex. Decoding
 * such a stream gives back exactly the bytes it was made from, and with a picture those are its
 * samples, because the row filtering a PNG picture carries is undone as well. The samples are then
 * deflated without row filtering. A stream stored without any filter is deflated too.
 *
 * <p>A stream with any other filter is left byte for byte as it was. JPEG, JPEG 2000, JBIG2 and CCITT
 * encode pictures in a way made for pictures, and decoding one of them gives back what the encoder
 * approximated rather than what it was given. Metadata is left as well, as is a stream whose data
 * stands in a file of its own rather than in the PDF.
 *
 * @param stream the stream, changed in place
 */
record RecompressedStream(COSStream stream) {

    private static final Set<COSName> GENERAL = Set.of(
        COSName.FLATE_DECODE, COSName.FLATE_DECODE_ABBREVIATION,
        COSName.LZW_DECODE, COSName.LZW_DECODE_ABBREVIATION,
        COSName.ASCII85_DECODE, COSName.ASCII85_DECODE_ABBREVIATION,
        COSName.ASCII_HEX_DECODE, COSName.ASCII_HEX_DECODE_ABBREVIATION
    );

    /**
     * Takes an object of a PDF as a stream to deflate again, when it is a stream.
     *
     * @param object any object of the PDF
     * @return the stream, or nothing when the object is not one
     */
    static Optional<RecompressedStream> of(COSBase object) {
        return Optional.of(object)
            .filter(COSStream.class::isInstance)
            .map(COSStream.class::cast)
            .map(RecompressedStream::new);
    }

    /**
     * Deflates the stream again, or leaves it as it was when that would lose anything.
     *
     * @throws IOException when the stream cannot be decoded
     */
    void deflated() throws IOException {
        if (this.recompressible()) {
            byte[] decoded = this.decoded();
            Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
            try (OutputStream output = new DeflaterOutputStream(this.stream().createRawOutputStream(), deflater)) {
                output.write(decoded);
            } finally {
                deflater.end();
            }
            this.stream().setItem(COSName.FILTER, COSName.FLATE_DECODE);
            this.stream().removeItem(COSName.DECODE_PARMS);
            this.stream().removeItem(COSName.DP);
        }
    }

    private byte[] decoded() throws IOException {
        try (InputStream input = this.stream().createInputStream()) {
            return input.readAllBytes();
        }
    }

    private boolean recompressible() {
        return !COSName.METADATA.equals(this.stream().getCOSName(COSName.TYPE))
            && !this.stream().containsKey(COSName.F)
            && this.filters().filter(GENERAL::containsAll).isPresent();
    }

    /*
     * The filters the stream is encoded with, in order, none at all for a stream stored as it is, or
     * nothing when an entry names no filter.
     */
    private Optional<List<COSName>> filters() {
        return Optional.ofNullable(this.stream().getFilters())
            .map(RecompressedStream::named)
            .orElseGet(() -> Optional.of(List.of()));
    }

    private static Optional<List<COSName>> named(COSBase filters) {
        List<COSBase> entries = filters instanceof COSArray array ? List.copyOf(array.toList()) : List.of(filters);
        List<COSName> names = entries.stream()
            .filter(COSName.class::isInstance)
            .map(COSName.class::cast)
            .toList();
        return Optional.of(names).filter(listed -> listed.size() == entries.size());
    }
}
