package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * What a person sees of a run is read off the terminal the display writes to, and the preview it
 * serves is a real server on a local port that the display closes when the run ends.
 */
class PreviewDisplayTest {

    private static final String DOCUMENT = "README.adoc";

    private static final long SHOWN = 2;

    private static final long EARLIER = 1;

    private static final Duration TOOK = Duration.ofMillis(1200);

    private static final JsonNode MARKS = JsonMapper.shared().readTree("[[\"README.adoc\",1]]");

    private static final JsonNode FINDINGS = JsonMapper.shared().readTree(
        "[{\"severity\":\"error\"},{\"severity\":\"warning\"},{\"severity\":\"warning\"}]"
    );

    private static final Pattern LINT_LINES = Pattern.compile("Lint (?:found|failed)");

    private final ByteArrayOutputStream produced;

    private final StreamConsole console;

    PreviewDisplayTest() {
        this.produced = new ByteArrayOutputStream();
        this.console = new StreamConsole(
            new PrintWriter(this.produced, true, StandardCharsets.UTF_8),
            new PrintWriter(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            new Terminal(false, false)
        );
    }

    @Test
    void showsTheFindingsOfTheShownRenderingAndNoOther(@TempDir Path root) {
        PreviewDisplay display = this.display(root);
        display.shown(
            rendered(), TOOK
        );
        display.linted(new Linted(EARLIER, FINDINGS));
        display.linted(new Linted(SHOWN, FINDINGS));
        display.closed(new Elapsed(TOOK));
        assertTrue(this.output().contains("Updated in 1.2s"), this.output());
        assertTrue(this.output().contains("Lint found 1 error and 2 warnings"), this.output());
        assertEquals(1, LINT_LINES.matcher(this.output()).results().count(), this.output());
    }

    @Test
    void statesWhyTheLintOfTheShownRenderingEndedWithoutAVerdict(@TempDir Path root) {
        PreviewDisplay display = this.display(root);
        display.shown(
            rendered(), TOOK
        );
        display.unlinted(new LintFailed(EARLIER, "An earlier rendering's lint"));
        display.unlinted(new LintFailed(SHOWN, "The vocabulary is missing"));
        display.closed(new Elapsed(TOOK));
        assertTrue(this.output().contains("Lint failed: The vocabulary is missing"), this.output());
        assertEquals(1, LINT_LINES.matcher(this.output()).results().count(), this.output());
    }

    @Test
    void countsTheFailedUpdatesInTheSummary(@TempDir Path root) {
        PreviewDisplay display = this.display(root);
        display.updating();
        display.failed("The include leaves the project", TOOK);
        display.settled();
        display.closed(new Elapsed(TOOK));
        assertTrue(this.output().contains("Update failed after 1.2s: The include leaves the project"), this.output());
        assertTrue(this.output().contains("after 0 successful updates and 1 failed update"), this.output());
    }

    @SneakyThrows
    private PreviewDisplay display(Path root) {
        Files.createDirectories(root.resolve(".git"));
        Files.writeString(root.resolve(DOCUMENT), "= Title\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new PreviewDisplay(
            new WatchedDocument(
                repository, repository.required(root.resolve(DOCUMENT)), DOCUMENT, GitDirectories.inRoot(root)
            ), this.console
        );
    }

    private String output() {
        return this.produced.toString(StandardCharsets.UTF_8);
    }

    private static Rendered rendered() {
        return new Rendered(
            SHOWN, "<p>Shown.</p>", MARKS, List.of(DOCUMENT), JsonMapper.shared().createArrayNode(),
            JsonMapper.shared().createArrayNode(), JsonMapper.shared().createObjectNode()
        );
    }
}
