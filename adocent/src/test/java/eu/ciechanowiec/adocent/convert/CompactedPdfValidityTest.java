package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.pdf.CompactedPdf;
import eu.ciechanowiec.adocent.convert.pdf.CompactionEvidence;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSNull;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.cos.COSObjectKey;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The recompressed PDF is a valid file, and nothing a reader decodes from it differs from the file it
 * was written from.
 *
 * <p>Validity is read with the PDF library in strict mode, which refuses a cross-reference it would
 * otherwise rebuild, and every object the cross-reference names has to resolve. Losslessness is read
 * by content rather than by object number, because writing a file again numbers its objects afresh:
 * the decoded bytes of every stream the document reaches, the stored bytes of every stream a picture
 * filter encodes, the text, and the pixels of every page are the same before and after.
 *
 * <p>Besides a rendering of the PDF backend, the files written again are PDFs other programs made, each
 * chosen for a structure a rendering may one day hold: LZW and ASCII85 streams, CCITT, JBIG2, JPEG 2000
 * and JPEG pictures, linearization, object streams already packed by another writer, and the metadata
 * stream of a tagged PDF/A.
 */
class CompactedPdfValidityTest {

    private static final Set<COSName> PICTURE_FILTERS = Set.of(
        COSName.DCT_DECODE, COSName.DCT_DECODE_ABBREVIATION, COSName.JPX_DECODE, COSName.JBIG2_DECODE,
        COSName.CCITTFAX_DECODE, COSName.CCITTFAX_DECODE_ABBREVIATION
    );

    private static final int PAGES = 4;

    private static final float RESOLUTION = 72;

    @Test
    void writesARenderingAValidFileThatDecodesToWhatItWasWrittenFrom(@TempDir Path root) {
        new CompactionEvidence(root).compared(FootnotePlacement.FLOATING);
        assertSameContent(root.resolve(CompactionEvidence.RAW), root.resolve(CompactionEvidence.COMPACTED));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "pdf-corpus/pmc-2005-bmc-genetics.pdf", "pdf-corpus/derived-rotated-pages.pdf",
            "pdf-corpus/scan-en-1911-alice-bw-jpx.pdf", "jpeg2000/rgb-alpha.pdf", "pdf-corpus/wiki-de-ligature.pdf",
            "pdf-corpus/derived-linearized.pdf", "pdf-corpus/derived-object-streams.pdf",
            "pdf-corpus/gen-libreoffice-en-tagged-pdfa.pdf"
        }
    )
    void writesAPdfOfAnotherProgramAValidFileThatDecodesToWhatItWasWrittenFrom(
        String fixture, @TempDir Path root
    ) {
        Path source = Path.of("src", "test", "resources").resolve(fixture);
        Path written = root.resolve("written.pdf");
        new CompactedPdf(CompactionEvidence.copying(source)).into(written);
        assertSameContent(source, written);
    }

    @SneakyThrows
    private static void assertSameContent(Path before, Path after) {
        try (
            PDDocument original = Loader.loadPDF(before.toFile());
            PDDocument written = new PDFParser(new RandomAccessReadBufferedFile(after.toFile())).parse(false)
        ) {
            assertEveryObjectResolves(written.getDocument());
            assertEquals(original.getNumberOfPages(), written.getNumberOfPages());
            assertEquals(sorted(streams(original, false)), sorted(streams(written, false)));
            assertEquals(sorted(streams(original, true)), sorted(streams(written, true)));
            assertEquals(new PDFTextStripper().getText(original), new PDFTextStripper().getText(written));
            assertEquals(pixels(original), pixels(written));
        }
    }

    @SneakyThrows
    private static void assertEveryObjectResolves(COSDocument document) {
        assertTrue(document.isXRefStream());
        for (COSObjectKey key : List.copyOf(document.getXrefTable().keySet())) {
            Optional<COSBase> resolved = Optional.ofNullable(document.getObjectFromPool(key).getObject());
            assertTrue(resolved.filter(object -> !(object instanceof COSNull)).isPresent(), key.toString());
        }
    }

    /*
     * A digest of every stream the document reaches from its trailer: of the stored bytes of a stream
     * a picture filter encodes, or of the decoded bytes of every other stream.
     */
    private static List<String> streams(PDDocument document, boolean pictures) {
        List<String> digests = new ArrayList<>();
        Set<COSBase> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<COSBase> pending = new ArrayDeque<>(List.of(document.getDocument().getTrailer()));
        while (!pending.isEmpty()) {
            resolved(pending.pop()).filter(visited::add).ifPresent(
                item -> {
                    digested(item, pictures).ifPresent(digests::add);
                    pending.addAll(children(item));
                }
            );
        }
        return digests;
    }

    private static Optional<COSBase> resolved(COSBase item) {
        return Optional.ofNullable(item instanceof COSObject object ? object.getObject() : item);
    }

    private static List<COSBase> children(COSBase item) {
        Stream<COSBase> entries = Stream.of(item)
            .filter(COSDictionary.class::isInstance)
            .map(COSDictionary.class::cast)
            .flatMap(dictionary -> dictionary.getValues().stream());
        Stream<COSBase> elements = Stream.of(item)
            .filter(COSArray.class::isInstance)
            .map(COSArray.class::cast)
            .flatMap(array -> List.copyOf(array.toList()).stream());
        return Stream.concat(entries, elements).toList();
    }

    private static Optional<String> digested(COSBase item, boolean pictures) {
        return Optional.of(item)
            .filter(COSStream.class::isInstance)
            .map(COSStream.class::cast)
            .filter(stream -> pictured(stream) == pictures)
            .map(stream -> digest(stream, pictures));
    }

    private static boolean pictured(COSStream stream) {
        return Optional.ofNullable(stream.getFilters())
            .map(filters -> filters instanceof COSArray array ? List.copyOf(array.toList()) : List.of(filters))
            .orElseGet(List::of)
            .stream()
            .filter(COSName.class::isInstance)
            .map(COSName.class::cast)
            .anyMatch(PICTURE_FILTERS::contains);
    }

    @SneakyThrows
    private static String digest(COSStream stream, boolean stored) {
        try (InputStream input = stored ? stream.createRawInputStream() : stream.createInputStream()) {
            return digest(input.readAllBytes());
        }
    }

    @SneakyThrows
    private static String digest(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static List<String> sorted(List<String> digests) {
        return digests.stream().sorted().toList();
    }

    /*
     * A digest of the pixels of each of the first pages, drawn at screen resolution.
     */
    private static List<String> pixels(PDDocument document) {
        PDFRenderer renderer = new PDFRenderer(document);
        return IntStream.range(0, Math.min(PAGES, document.getNumberOfPages()))
            .mapToObj(page -> pixels(renderer, page))
            .toList();
    }

    @SneakyThrows
    private static String pixels(PDFRenderer renderer, int page) {
        BufferedImage image = renderer.renderImageWithDPI(page, RESOLUTION, ImageType.RGB);
        int[] samples = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        ByteBuffer bytes = ByteBuffer.allocate(samples.length * Integer.BYTES);
        bytes.asIntBuffer().put(samples);
        return digest(bytes.array());
    }
}
