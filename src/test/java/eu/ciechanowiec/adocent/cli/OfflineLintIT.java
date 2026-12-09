package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A lint the archive performs on the host reads nothing outside the repository it lints and looks no
 * name up anywhere but in the hosts file the process names.
 *
 * <p>The archive is started as {@link TracedRun} starts it, the way the launcher does, so the lint is
 * performed by the one file a reader installs. It is performed in the process rather than handed to a
 * container, since the host this runs on is one the model runtime is built for, and it writes nothing
 * to standard error, so the archive grants what its libraries ask of the runtime. The temporary
 * directory it is given is gone once the run has ended, with the native library the model runtime
 * unpacked into it.
 *
 * <p>The project
 * cites a PDF with a text layer set in a font the PDF leaves out, which makes the PDF library choose a
 * font, and a scanned PDF, which makes the run render pages and recognize text with the models. Git is
 * a program of its own, which the record does not see, so what it reads is proven where it is asked.
 */
class OfflineLintIT {

    private static final String OPENING = "The retention period is 90 calendar days.";

    private static final Path SCANNED = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    private static final String SOURCES = ".adocent/resources/sources";

    private static final String DOCUMENT = "offline.adoc";

    private static final float FONT_SIZE = 12;

    private static final float MARGIN = 72;

    private static final float TOP = 700;

    /*
     * The archive is run with the libraries it carries whole unpacked beside it, as the build leaves
     * them, and as a copy with nothing beside it. The copy unpacks them into its temporary directory,
     * which it is given inside the workspace, so they are read there and are gone with the directory
     * once the run has ended.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void lintsWithoutReadingOutsideTheRepositoryOrLookingAnythingUp(boolean bare, @TempDir Path workspace) {
        TracedRun run = bare ? TracedRun.bare(workspace) : new TracedRun(workspace);
        Path project = workspace.resolve("project");
        Outcome initialized = TracedRun.initialized(created(project));
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        written(project);
        Traced linted = run.traced(project, "lint", DOCUMENT, "--json");
        Outcome outcome = linted.outcome();
        assertNotEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertEquals("", outcome.diagnostics());
        assertTrue(outcome.output().contains("\"findings\""), outcome.output());
        assertFalse(outcome.output().contains("Source.Quote"), outcome.output());
        assertEquals(List.of(), linted.readInHome());
        assertEquals(List.of(), linted.readOutside());
        assertTrue(linted.readItsHostsFile());
        assertEquals(List.of(), linted.left());
    }

    @SneakyThrows
    private static Path created(Path directory) {
        return Files.createDirectories(directory);
    }

    @SneakyThrows
    private static void written(Path project) {
        Path sources = project.resolve(SOURCES);
        textLayer(sources.resolve("retention.pdf"));
        Files.copy(SCANNED, sources.resolve("scanned-statute-1919.pdf"));
        String starter = Files.readString(project.resolve("README.adoc"));
        String header = starter.substring(0, starter.indexOf("== Introduction"));
        String body = """
            == Sources Read

            The retention period is settled by the copy.footnote:copy-note[<<copy>>, page 1: "+%s+"]

            The statute concerns the journal.footnote:statute-note[<<statute>>, page 1: "+Ustawa+"]

            [[sources]]
            == Sources

            . [[copy,The copy]]_The copy_
            [horizontal.source-fields]
            Archived as:: `%s/retention.pdf`

            . [[statute,The statute]]_The statute_
            [horizontal.source-fields]
            Archived as:: `%s/scanned-statute-1919.pdf`
            """.formatted(OPENING, SOURCES, SOURCES);
        Files.writeString(project.resolve(DOCUMENT), header + body);
        IsolatedAccount.configured().git().required(project, "Staging failed", List.of("add", "--all"));
        IsolatedAccount.configured().git().required(
            project, "Committing failed", List.of("commit", "--quiet", "--message", "Add the offline document")
        );
    }

    /*
     * One page whose words are set in a standard font the PDF names and leaves out.
     */
    @SneakyThrows
    private static void textLayer(Path file) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            lettered(document, page);
            document.save(file.toFile());
        }
    }

    @SneakyThrows
    private static void lettered(PDDocument document, PDPage page) {
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
            content.beginText();
            content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), FONT_SIZE);
            content.newLineAtOffset(MARGIN, TOP);
            content.showText(OPENING);
            content.endText();
        }
    }
}
