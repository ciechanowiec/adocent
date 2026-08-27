package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Where one output format writes, what it is called there, and what a failed write leaves behind.
 *
 * <p>The name of an output replaces only the final {@code .adoc} suffix, so a document whose name
 * carries a language marker keeps it. That is read here over a document named the way the
 * specification names one, because a name split on the first dot instead of the last loses the
 * marker silently.
 *
 * <p>Content reaches the file through a scratch file and one move, so a conversion that fails leaves
 * the previous output whole and leaves no scratch file beside it.
 */
class OutputTargetTest {

    private static final String DOCUMENT = "README.pl.adoc";

    private static final String PREVIOUS = "the previous conversion";

    private static final String WRITTEN = "the new conversion";

    private static final String SCRATCH = "README.pl.pdf.part";

    private static final String FAILURE = "the rendering gave up";

    @Test
    @SneakyThrows
    void namesTheOutputBesideTheDocumentReplacingOnlyTheFinalAdocSuffix(@TempDir Path root) {
        SafePath document = ConvertWorkspace.at(root).written(DOCUMENT, "= Title\n");
        assertEquals(
            List.of(
                root.resolve("README.pl.html"),
                root.resolve("README.pl.pdf"),
                root.resolve("README.pl.docx")
            ),
            List.of(
                new OutputFile(document, OutputFormat.HTML).path(),
                new OutputFile(document, OutputFormat.PDF).path(),
                new OutputFile(document, OutputFormat.DOCX).path()
            )
        );
    }

    @Test
    void findsEveryFormatTheConversionOptionAccepts() {
        assertEquals(
            List.of(OutputFormat.HTML, OutputFormat.PDF, OutputFormat.DOCX),
            List.of(OutputFormat.named("html"), OutputFormat.named("pdf"), OutputFormat.named("docx"))
        );
    }

    @Test
    void refusesAConversionOptionNamingNoFormatOfTheThree() {
        assertEquals(
            "The output format epub is not one of html, pdf, docx",
            assertThrows(FailedRunException.class, () -> OutputFormat.named("epub")).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void replacesWhatTheOutputFileHeldWithWhatTheRenderingWrote(@TempDir Path root) {
        OutputFile output = pdf(root);
        Files.writeString(output.path(), PREVIOUS);
        output.replacedBy(OutputTargetTest::written);
        assertEquals(WRITTEN, Files.readString(output.path()));
    }

    @Test
    @SneakyThrows
    void leavesNoScratchFileBehindAConversionThatSucceeded(@TempDir Path root) {
        OutputFile output = pdf(root);
        output.replacedBy(OutputTargetTest::written);
        assertFalse(Files.exists(root.resolve(SCRATCH)));
    }

    @Test
    @SneakyThrows
    void leavesTheOutputFileWholeWhenTheRenderingGivesUp(@TempDir Path root) {
        OutputFile output = pdf(root);
        Files.writeString(output.path(), PREVIOUS);
        assertThrows(
            FailedRunException.class,
            () -> output.replacedBy(
                scratch -> {
                    written(scratch);
                    throw new FailedRunException(FAILURE);
                }
            )
        );
        assertEquals(
            List.of(PREVIOUS, false),
            List.of(Files.readString(output.path()), Files.exists(root.resolve(SCRATCH)))
        );
    }

    @Test
    @SneakyThrows
    void refusesWhenTheOutputFileCannotBeReplacedByTheScratchFile(@TempDir Path root) {
        OutputFile output = pdf(root);
        Files.createDirectories(output.path().resolve("occupied"));
        assertEquals(
            "The output file %s cannot be replaced".formatted(output.path()),
            assertThrows(
                FailedRunException.class,
                () -> output.replacedBy(OutputTargetTest::written)
            ).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void leavesNoScratchFileBehindAnOutputFileItCouldNotReplace(@TempDir Path root) {
        OutputFile output = pdf(root);
        Files.createDirectories(output.path().resolve("occupied"));
        assertThrows(
            FailedRunException.class, () -> output.replacedBy(OutputTargetTest::written)
        );
        assertFalse(Files.exists(root.resolve(SCRATCH)));
    }

    @SneakyThrows
    private static OutputFile pdf(Path root) {
        return new OutputFile(
            ConvertWorkspace.at(root).written(DOCUMENT, "= Title\n"), OutputFormat.PDF
        );
    }

    @SneakyThrows
    private static void written(Path scratch) {
        Files.writeString(scratch, WRITTEN);
    }
}
