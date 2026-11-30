package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the recompression asks of qpdf, and what an export is left with when qpdf does not deliver.
 *
 * <p>A recording executable stands in for qpdf, so each way the real one can end is provoked on demand:
 * writing the file it is handed, refusing with the exit code of an error or of a warning, never answering, and not
 * being there at all. A failing call goes through the output file of an export, which is what decides
 * whether the file an earlier run wrote survives.
 */
class CompactedPdfCallTest {

    private static final List<String> ASKED = List.of(
        "--deterministic-id", "--object-streams=generate", "--recompress-flate", "--compression-level=9"
    );

    private static final String RENDERED = "%PDF-1.4 rendered";

    private static final String STALE = "what an earlier run wrote";

    private static final String OUTPUT = "document.pdf";

    private static final Duration PATIENT = Duration.ofMinutes(1);

    @Test
    void asksForObjectStreamsAndTheStrongestCompressionBetweenIntermediatesItRemoves(
        @TempDir Path root, @TempDir Path aside
    ) {
        RecordingQpdf qpdf = RecordingQpdf.answering(aside);
        Path target = root.resolve("answered.pdf.part");
        new CompactedPdf(writing(), qpdf.command(PATIENT)).into(target);
        List<String> recorded = qpdf.recorded();
        assertEquals(ASKED, recorded.subList(0, ASKED.size()));
        List<String> opened = recorded.subList(ASKED.size(), recorded.size());
        assertEquals(2, opened.size(), recorded.toString());
        for (String intermediate : opened) {
            assertTrue(intermediate.endsWith(".pdf"), intermediate);
            assertFalse(intermediate.startsWith(root.toString()), intermediate);
            assertFalse(Files.exists(Path.of(intermediate)), intermediate);
        }
        assertEquals(RENDERED, latin(target));
    }

    @Test
    void reportsAQpdfThatRefusesThePdf(@TempDir Path root, @TempDir Path aside) {
        RecordingQpdf qpdf = RecordingQpdf.refusing(aside, "damaged xref table", 2);
        String failure = failed(root, qpdf.command(PATIENT));
        assertTrue(failure.contains("refused the PDF"), failure);
        assertTrue(failure.contains("damaged xref table"), failure);
        assertLeftNothing(root, qpdf);
    }

    @Test
    void reportsAQpdfThatOnlyWarnsRatherThanKeepingARepairedPdf(@TempDir Path root, @TempDir Path aside) {
        RecordingQpdf qpdf = RecordingQpdf.refusing(aside, "operation succeeded with warnings", 3);
        String failure = failed(root, qpdf.command(PATIENT));
        assertTrue(failure.contains("operation succeeded with warnings"), failure);
        assertLeftNothing(root, qpdf);
    }

    @Test
    void endsAQpdfThatNeverAnswers(@TempDir Path root, @TempDir Path aside) {
        RecordingQpdf qpdf = RecordingQpdf.stalling(aside);
        String failure = failed(root, qpdf.command(Duration.ofSeconds(1)));
        assertTrue(failure.contains("did not finish the PDF compression"), failure);
        assertLeftNothing(root, qpdf);
    }

    @Test
    void asksForQpdfWhenItCannotBeCalled(@TempDir Path root, @TempDir Path aside) {
        String failure = failed(root, new QpdfCommand(aside.resolve("absent").toString(), PATIENT));
        assertTrue(failure.contains("needs the"), failure);
        assertEquals(STALE, latin(root.resolve(OUTPUT)));
        assertFalse(Files.exists(root.resolve(OUTPUT + ".part")));
    }

    /*
     * Replaces an output file an earlier run wrote through the given qpdf, the way an export does.
     */
    private static String failed(Path root, QpdfCommand command) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath document = workspace.written(CompactionEvidence.DOCUMENT);
        workspace.written(OUTPUT, STALE);
        OutputFile output = new OutputFile(workspace.repository(), document, OutputFormat.PDF);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> output.replacedBy(new CompactedPdf(writing(), command))
        );
        return String.valueOf(failure.getMessage());
    }

    private static void assertLeftNothing(Path root, RecordingQpdf qpdf) {
        assertEquals(STALE, latin(root.resolve(OUTPUT)));
        assertFalse(Files.exists(root.resolve(OUTPUT + ".part")));
        List<String> recorded = qpdf.recorded();
        for (String intermediate : recorded.subList(ASKED.size(), recorded.size())) {
            assertFalse(Files.exists(Path.of(intermediate)), intermediate);
        }
    }

    private static Rendering writing() {
        return CompactedPdfCallTest::written;
    }

    @SneakyThrows
    private static void written(Path target) {
        Files.writeString(target, RENDERED, StandardCharsets.ISO_8859_1);
    }

    @SneakyThrows
    private static String latin(Path file) {
        return Files.readString(file, StandardCharsets.ISO_8859_1);
    }
}
