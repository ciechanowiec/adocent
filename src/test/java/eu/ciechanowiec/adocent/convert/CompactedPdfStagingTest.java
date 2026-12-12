package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.pdf.CompactedPdf;
import eu.ciechanowiec.adocent.convert.pdf.CompactionEvidence;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Where the recompression keeps the rendering it starts from, and what an export is left with when the
 * recompression does not deliver.
 *
 * <p>The rendering stands in for the PDF backend and writes down the file it was handed, so the
 * intermediate can be looked for afterwards. A failing recompression goes through the output file of
 * an export, which is what decides whether the file an earlier run wrote survives.
 */
class CompactedPdfStagingTest {

    private static final String STALE = "what an earlier run wrote";

    private static final String OUTPUT = "document.pdf";

    private static final String SCRATCH = OUTPUT + ".part";

    @Test
    @SneakyThrows
    void rendersOutsideTheProjectIntoAPdfNamedIntermediateItRemoves(@TempDir Path root) {
        Recorded rendering = new Recorded(CompactedPdfStagingTest::blank);
        Path target = root.resolve("answered.pdf.part");
        new CompactedPdf(rendering).into(target);
        Path intermediate = rendering.only();
        assertTrue(intermediate.getFileName().toString().endsWith(".pdf"), intermediate.toString());
        assertFalse(intermediate.startsWith(root), intermediate.toString());
        assertFalse(Files.exists(intermediate), intermediate.toString());
        try (PDDocument written = Loader.loadPDF(target.toFile())) {
            assertEquals(1, written.getNumberOfPages());
        }
    }

    @Test
    void reportsARenderingThatIsNoPdfAndKeepsWhatAnEarlierRunWrote(@TempDir Path root) {
        Recorded rendering = new Recorded(CompactedPdfStagingTest::notPdf);
        String failure = failed(root, rendering);
        assertTrue(failure.contains("cannot be compressed"), failure);
        assertLeftNothing(root, rendering);
    }

    @Test
    void passesOnARenderingThatFailedAndKeepsWhatAnEarlierRunWrote(@TempDir Path root) {
        Recorded rendering = new Recorded(CompactedPdfStagingTest::stopped);
        String failure = failed(root, rendering);
        assertTrue(failure.startsWith("The PDF backend stopped before writing"), failure);
        assertLeftNothing(root, rendering);
    }

    /*
     * Replaces an output file an earlier run wrote through the given rendering, the way an export does.
     */
    private static String failed(Path root, Rendering rendering) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath document = workspace.written(CompactionEvidence.DOCUMENT);
        workspace.written(OUTPUT, STALE);
        OutputFile output = new OutputFile(workspace.repository(), document, OutputFormat.PDF);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> output.replacedBy(new CompactedPdf(rendering))
        );
        return String.valueOf(failure.getMessage());
    }

    @SneakyThrows
    private static void assertLeftNothing(Path root, Recorded rendering) {
        assertEquals(STALE, Files.readString(root.resolve(OUTPUT), StandardCharsets.ISO_8859_1));
        assertFalse(Files.exists(root.resolve(SCRATCH)));
        Path intermediate = rendering.only();
        assertFalse(Files.exists(intermediate), intermediate.toString());
    }

    @SneakyThrows
    private static void notPdf(Path target) {
        Files.writeString(target, "%PDF-1.4 rendered", StandardCharsets.ISO_8859_1);
    }

    private static void stopped(Path target) {
        throw new FailedRunException("The PDF backend stopped before writing %s".formatted(target));
    }

    @SneakyThrows
    private static void blank(Path target) {
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(target.toFile());
        }
    }

    /**
     * A rendering that writes down every file it was handed before writing it.
     *
     * @param writing what it writes into the file
     * @param handed  the files it was handed, in order
     */
    private record Recorded(Rendering writing, List<Path> handed) implements Rendering {

        Recorded(Rendering writing) {
            this(writing, new ArrayList<>());
        }

        @Override
        public void into(Path target) {
            this.handed().add(target);
            this.writing().into(target);
        }

        Path only() {
            assertEquals(1, this.handed().size(), this.handed().toString());
            return this.handed().getFirst();
        }
    }
}
