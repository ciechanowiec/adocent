package eu.ciechanowiec.adocent.convert.pdf;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import lombok.SneakyThrows;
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
 * <p>The stream belongs to its document, which closes it, so it is never handed out from here.
 */
final class RecompressedStream {

    private static final Set<COSName> GENERAL = Set.of(
        COSName.FLATE_DECODE, COSName.FLATE_DECODE_ABBREVIATION,
        COSName.LZW_DECODE, COSName.LZW_DECODE_ABBREVIATION,
        COSName.ASCII85_DECODE, COSName.ASCII85_DECODE_ABBREVIATION,
        COSName.ASCII_HEX_DECODE, COSName.ASCII_HEX_DECODE_ABBREVIATION
    );

    private final COSStream stream;

    private RecompressedStream(COSStream stream) {
        this.stream = stream;
    }

    /**
     * Takes an object of a PDF as a stream to deflate again.
     *
     * @param object any object of the PDF
     * @return the stream, or nothing when the object is no stream or when deflating it again would lose
     *         anything
     */
    static Optional<RecompressedStream> of(COSBase object) {
        return Optional.of(object)
            .filter(COSStream.class::isInstance)
            .map(COSStream.class::cast)
            .filter(RecompressedStream::recompressible)
            .map(RecompressedStream::new);
    }

    /**
     * Decodes the stream.
     *
     * <p>A stream that cannot be decoded raises the exception the PDF library reports for it.
     *
     * @return the bytes the stream was made from
     */
    @SneakyThrows
    byte[] decoded() {
        try (InputStream input = this.stream.createInputStream()) {
            return input.readAllBytes();
        }
    }

    /**
     * Deflates bytes at the strongest level.
     *
     * @param decoded the bytes to deflate
     * @return the deflated bytes
     */
    @SneakyThrows
    static byte[] deflated(byte[] decoded) {
        ByteArrayOutputStream deflated = new ByteArrayOutputStream();
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try (OutputStream output = new DeflaterOutputStream(deflated, deflater)) {
            output.write(decoded);
        } finally {
            deflater.end();
        }
        return deflated.toByteArray();
    }

    /**
     * Writes deflated bytes in the place of the ones the stream holds.
     *
     * @param deflated the decoded bytes of the stream, deflated
     */
    @SneakyThrows
    void replacedBy(byte[] deflated) {
        try (OutputStream output = this.stream.createRawOutputStream()) {
            output.write(deflated);
        }
        this.stream.setItem(COSName.FILTER, COSName.FLATE_DECODE);
        this.stream.removeItem(COSName.DECODE_PARMS);
        this.stream.removeItem(COSName.DP);
    }

    private static boolean recompressible(COSStream stream) {
        return !COSName.METADATA.equals(stream.getCOSName(COSName.TYPE))
            && !stream.containsKey(COSName.F)
            && filters(stream).filter(GENERAL::containsAll).isPresent();
    }

    /*
     * The filters the stream is encoded with, in order, none at all for a stream stored as it is, or
     * nothing when an entry names no filter.
     */
    private static Optional<List<COSName>> filters(COSStream stream) {
        return Optional.ofNullable(stream.getFilters())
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
