package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdfwriter.compress.COSWriterCompressionPool;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * A rendered PDF written again, smaller and with the same content.
 *
 * <p>The PDF backend embeds a picture with the compression the program that saved it chose, and it
 * writes every dictionary of the document as an object of its own. The PDF library the archive
 * carries writes the rendering again: every stream {@link RecompressedStream} can decode without loss
 * is deflated again at the strongest level, and the dictionaries are packed into object streams. A
 * deflated picture is decoded down to its samples, row filtering included, and those same samples are
 * deflated again without row filtering, so the pixels a reader decodes are the bytes they were. A JPEG
 * picture is copied unchanged.
 *
 * <p>Object streams need PDF 1.5, which is the version the written file declares unless the rendering
 * already declared a later one. The library declares PDF 1.6 in the header of every file it packs into
 * object streams, and in the catalog of a document that declares less, although object streams and the
 * cross-reference stream that indexes them were introduced with PDF 1.5. The document is therefore
 * handed to the library as PDF 1.6 already, which leaves its catalog as it was, and the header the
 * library wrote is then written over in place. The header is the first line of the file and both
 * versions are spelled in as many bytes, so no offset the cross-reference records moves.
 *
 * <p>The rendering is written to a file outside the project of the author and read back from there,
 * and the file written again is the target. A rendering that takes several passes, as floating
 * footnotes do, finishes all of them before it is written again once. The intermediate is removed
 * once the writing has ended, whichever way it turns out.
 *
 * <p>The document identifier is derived from the bytes of the rendering rather than drawn at random,
 * so the same rendering always gives the same file.
 *
 * @param pdf the conversion that renders the PDF
 */
record CompactedPdf(Rendering pdf) implements Rendering {

    private static final String PREFIX = "adocent-pdf";

    private static final String SUFFIX = ".pdf";

    private static final String HEADER = "%PDF-";

    private static final float OBJECT_STREAMS = 1.5F;

    private static final float WRITTEN = COSWriterCompressionPool.MINIMUM_SUPPORTED_VERSION;

    private static final String DIGEST = "SHA-256";

    private static final int IDENTIFIER_LENGTH = 16;

    /*
     * How much of what the writing holds is kept in memory before the rest goes to temporary files, so
     * that a document full of large pictures is not held whole in memory.
     */
    private static final long MEMORY = 64L * 1024 * 1024;

    @Override
    public void into(Path target) {
        Path rendered = staged();
        try {
            this.pdf().into(rendered);
            compacted(rendered, target);
        } finally {
            discarded(rendered);
        }
    }

    private static void compacted(Path source, Path target) {
        try {
            float declared = written(source, target);
            restated(target, declared);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The rendered PDF cannot be compressed: %s".formatted(exception.getMessage()), exception
            );
        }
    }

    /*
     * Writes the rendering again and answers with the version the written file is to declare.
     */
    private static float written(Path source, Path target) throws IOException {
        try (
            PDDocument document = Loader.loadPDF(source.toFile(), MemoryUsageSetting.setupMixed(MEMORY).streamCache);
            OutputStream output = new BufferedOutputStream(Files.newOutputStream(target))
        ) {
            recompressed(document.getDocument());
            identified(document.getDocument(), identifier(source));
            float declared = Math.max(OBJECT_STREAMS, document.getVersion());
            document.getDocument().setVersion(Math.max(WRITTEN, declared));
            document.save(output, CompressParameters.DEFAULT_COMPRESSION);
            return declared;
        }
    }

    /*
     * The streams are listed in full before any of them is written again, so the cross-reference is not
     * walked while the objects it names change.
     */
    private static void recompressed(COSDocument structure) {
        List.copyOf(structure.getXrefTable().keySet()).stream()
            .map(key -> structure.getObjectFromPool(key).getObject())
            .map(RecompressedStream::new)
            .toList()
            .forEach(RecompressedStream::deflated);
    }

    private static void identified(COSDocument structure, byte[] identifier) {
        structure.getTrailer().setItem(
            COSName.ID, new COSArray(List.of(new COSString(identifier), new COSString(identifier)))
        );
    }

    /*
     * Writes the declared version over the one the library wrote into the header, when they differ.
     */
    private static void restated(Path file, float declared) throws IOException {
        byte[] library = header(Math.max(WRITTEN, declared));
        byte[] stated = header(declared);
        if (!Arrays.equals(library, stated)) {
            overwritten(file, library, stated);
        }
    }

    private static void overwritten(Path file, byte[] library, byte[] stated) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            ByteBuffer found = ByteBuffer.allocate(library.length);
            channel.read(found, 0);
            if (!Arrays.equals(found.array(), library) || library.length != stated.length) {
                throw new IOException(
                    "the written file does not open with the header %s".formatted(
                        new String(library, StandardCharsets.ISO_8859_1)
                    )
                );
            }
            if (channel.write(ByteBuffer.wrap(stated), 0) != stated.length) {
                throw new IOException("the declared version could not be written into the header");
            }
        }
    }

    private static byte[] header(float version) {
        return (HEADER + version).getBytes(StandardCharsets.ISO_8859_1);
    }

    /*
     * The first bytes of a digest of the rendering, which names the same rendering the same way every
     * time and two renderings differently.
     */
    private static byte[] identifier(Path rendering) throws IOException {
        MessageDigest digest = digest();
        try (InputStream input = new DigestInputStream(Files.newInputStream(rendering), digest)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        return Arrays.copyOf(digest.digest(), IDENTIFIER_LENGTH);
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance(DIGEST);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Every Java runtime provides %s".formatted(DIGEST), exception);
        }
    }

    private static Path staged() {
        try {
            return Files.createTempFile(PREFIX, SUFFIX);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The PDF conversion cannot create the file it compresses the PDF from", exception
            );
        }
    }

    /*
     * Takes the intermediate away once the writing has ended. What went wrong is what the run reports,
     * so a cleanup that cannot finish leaves the intermediate where it lies rather than raising a
     * second failure over the one already on its way out and saying nothing of it.
     */
    private static void discarded(Path intermediate) {
        try {
            Files.deleteIfExists(intermediate);
        } catch (IOException _) {
            // The intermediate is written outside the project of the author and is nothing they read.
        }
    }
}
