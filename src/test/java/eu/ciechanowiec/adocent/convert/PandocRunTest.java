package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The one call of the conversion pipeline that crosses into a program adocent does not carry.
 *
 * <p>The call is made against a recording executable standing where Pandoc stands, so the arguments
 * that really crossed the process boundary are read back as the executable received them and every
 * way the call can end is exercised for real rather than described.
 *
 * <p>What the recording executable answers with is a DOCX the real Pandoc produced from the fixture
 * document, which keeps the answer of the boundary the answer a real run would carry onward.
 */
class PandocRunTest {

    private static final String DOCUMENT = "document.adoc";

    private static final String RENDERED = "pandoc.docx";

    private static final String TARGET = "output.docx";

    private static final String DOCBOOK = "<article><para>said</para></article>";

    private static final String REFUSAL = "no such reader";

    @Test
    @SneakyThrows
    void callsTheCommandWithTheArgumentsTheConversionIsDueToCallItWith(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        RecordingPandoc pandoc = RecordingPandoc.answering(root, this.rendering(root));
        Path reference = ConvertWorkspace.copied(RENDERED, root.resolve("reference.docx"));
        Path target = root.resolve(TARGET);
        new PandocRun(pandoc.command(), document(workspace)).converted(DOCBOOK, reference, target);
        assertEquals(
            List.of(
                "--from", "docbook", "--to", "docx", "--toc", "--toc-depth=5",
                "--metadata=toc-title:Table of Contents", "--metadata=lang:en-US",
                "--reference-doc=" + reference, "--output"
            ),
            pandoc.recorded().subList(0, 10)
        );
    }

    @Test
    @SneakyThrows
    void titlesTheTableOfContentsInTheLanguageOfTheDocument(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        RecordingPandoc pandoc = RecordingPandoc.answering(root, this.rendering(root));
        SourceDocument polish = new SourceDocument(
            workspace.written(DOCUMENT, "= Tytuł\n:lang: pl\n\nPowiedziane.\n"), Language.POLISH
        );
        new PandocRun(pandoc.command(), polish).converted(DOCBOOK, this.rendering(root), root.resolve(TARGET));
        assertEquals(
            List.of("--metadata=toc-title:Spis treści", "--metadata=lang:pl-PL"),
            pandoc.recorded().subList(6, 8)
        );
    }

    @Test
    @SneakyThrows
    void writesWhatTheCommandAnswersWithToTheTargetItWasGiven(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path rendering = this.rendering(root);
        RecordingPandoc pandoc = RecordingPandoc.answering(root, rendering);
        Path target = root.resolve(TARGET);
        new PandocRun(pandoc.command(), document(workspace)).converted(DOCBOOK, rendering, target);
        assertEquals(
            List.of(Files.readAllBytes(rendering).length, true),
            List.of(Files.readAllBytes(target).length, Files.exists(target))
        );
    }

    @Test
    @SneakyThrows
    void refusesTheDocumentSayingWhatTheCommandSaidBeforeItRefused(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        RecordingPandoc pandoc = RecordingPandoc.refusing(root, REFUSAL);
        PandocRun run = new PandocRun(pandoc.command(), document(workspace));
        assertEquals(
            "The %s command refused the document, saying: %s"
                .formatted(pandoc.executable(), REFUSAL),
            assertThrows(
                FailedRunException.class,
                () -> run.converted(DOCBOOK, this.rendering(root), root.resolve(TARGET))
            ).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void leavesTheTargetUnwrittenWhenTheCommandRefuses(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        RecordingPandoc pandoc = RecordingPandoc.refusing(root, REFUSAL);
        PandocRun run = new PandocRun(pandoc.command(), document(workspace));
        Path target = root.resolve(TARGET);
        assertThrows(
            FailedRunException.class,
            () -> run.converted(DOCBOOK, this.rendering(root), target)
        );
        assertFalse(Files.exists(target));
    }

    @Test
    @SneakyThrows
    void refusesWhenTheCommandNamedIsOneTheHostCannotCall(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        Path absent = root.resolve("absent-pandoc");
        PandocRun run = new PandocRun(new PandocCommand(absent.toString(), ExternalCall.PATIENCE), document(workspace));
        assertEquals(
            "The DOCX conversion needs the %s command, which could not be called".formatted(absent),
            assertThrows(
                FailedRunException.class,
                () -> run.converted(DOCBOOK, this.rendering(root), root.resolve(TARGET))
            ).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void saysTheCommandDidNotFinishWhenItStopsAnsweringRatherThanThatItCouldNotBeCalled(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        RecordingPandoc pandoc = RecordingPandoc.stalling(root);
        Duration patience = Duration.ofSeconds(1);
        PandocRun run = new PandocRun(pandoc.command(patience), document(workspace));
        Path target = root.resolve(TARGET);
        assertEquals(
            "The %s command did not finish the DOCX conversion: The external tool timed out after %s"
                .formatted(pandoc.executable(), patience),
            assertThrows(FailedRunException.class, () -> run.converted(DOCBOOK, this.rendering(root), target))
                .getMessage()
        );
        assertFalse(Files.exists(target));
    }

    /*
     * Writes out the DOCX the real Pandoc produced from the fixture document.
     */
    private Path rendering(Path root) {
        return ConvertWorkspace.copied(RENDERED, root.resolve(RENDERED));
    }

    private static SourceDocument document(ConvertWorkspace workspace) {
        return new SourceDocument(workspace.written(DOCUMENT, "= Title\n\nSaid.\n"));
    }
}
