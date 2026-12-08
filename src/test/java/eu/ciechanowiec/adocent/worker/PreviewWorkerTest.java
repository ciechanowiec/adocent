package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.RenderFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.StateUnseen;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.nio.channels.Channels;
import java.nio.channels.Pipe;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class PreviewWorkerTest {

    private static final Duration PATIENCE = Duration.ofMillis(300);

    private static final long WAIT_SECONDS = 45;

    private static final String TEXT = """
        = Preview Title

        == First Section

        A paragraph of the first section.

        * an item,
        * another item.
        """;

    private static final int PARAGRAPH_LINE = 5;

    @Test
    void rendersTheDocumentWithItsBlocksMarkedByTheLinesTheyStartAt(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        try (Served served = Served.by(project)) {
            served.asked(1);
            Rendered rendered = assertInstanceOf(Rendered.class, served.answer());
            int paragraph = paragraphPosition(rendered.marks());
            assertTrue(paragraph >= 0, rendered.marks().toString());
            assertTrue(rendered.html().contains("paragraph adocent-mark-" + paragraph), rendered.html());
            assertTrue(rendered.files().contains(WorkerProject.DOCUMENT), rendered.files().toString());
        }
    }

    @Test
    void answersWithHowTheRenderedSourceDiffersFromTheLastCommit(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        try (Served served = Served.by(project)) {
            served.asked(1);
            Rendered rendered = assertInstanceOf(Rendered.class, served.answer());
            JsonNode change = rendered.changes().path(0);
            assertEquals(WorkerProject.DOCUMENT, change.path("path").asString(), rendered.changes().toString());
            assertTrue(change.path("now").valueStream().anyMatch(line -> "= Preview Title".equals(line.asString())));
        }
    }

    @Test
    void answersWithTheImagesWhoseFilesDifferFromTheLastCommit(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT + "\nimage::plan.png[Plan]\n");
        project.written("plan.png", "committed");
        GitProgram git = IsolatedAccount.configured().git();
        git.required(workspace, "Staging failed", List.of("add", "--all"));
        git.required(workspace, "Committing failed", List.of("commit", "--quiet", "--message", "Commit the image"));
        project.written("plan.png", "changed");
        try (Served served = Served.by(project)) {
            served.asked(1);
            Rendered rendered = assertInstanceOf(Rendered.class, served.answer());
            JsonNode picture = rendered.pictures().path(0);
            assertEquals("plan.png", picture.path("path").asString(), rendered.pictures().toString());
            assertEquals("[[\"README.adoc\",10]]", picture.path("uses").toString());
            String carried = rendered.blobs().path(picture.path("was").asString()).asString();
            assertEquals("committed", new String(Base64.getDecoder().decode(carried), StandardCharsets.UTF_8));
        }
    }

    @Test
    @SneakyThrows
    void lintsTheRenderedStateAfterAnsweringWithTheRendering(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        try (Served served = Served.by(project)) {
            served.asked(1);
            assertInstanceOf(Rendered.class, served.answer());
            Linted linted = assertInstanceOf(Linted.class, served.answer());
            assertEquals(1, linted.update());
            assertTrue(linted.findings().isArray(), linted.findings().toString());
        }
        assertEquals(TEXT, Files.readString(project.document().value()));
    }

    @Test
    void answersThatTheFilesNeverReachedTheStatesTheRequestNamed(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        try (Served served = Served.by(project)) {
            served.asked(new UpdateRequest(2, FileDigests.of(Map.of(WorkerProject.DOCUMENT, "0123"))));
            assertEquals(new StateUnseen(2), served.answer());
        }
    }

    @Test
    void answersWhyTheDocumentDidNotRender(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT + "\ninclude::../outside.adoc[]\n");
        try (Served served = Served.by(project)) {
            served.asked(3);
            RenderFailed failed = assertInstanceOf(RenderFailed.class, served.answer());
            assertTrue(failed.reason().contains("Project path safety"), failed.reason());
        }
    }

    @Test
    @SneakyThrows
    void answersWhyTheRenderedStateCouldNotBeLinted(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        Files.delete(workspace.resolve(".adocent/vocabulary.txt"));
        try (Served served = Served.by(project)) {
            served.asked(4);
            assertInstanceOf(Rendered.class, served.answer());
            LintFailed failed = assertInstanceOf(LintFailed.class, served.answer());
            assertTrue(failed.reason().contains("vocabulary"), failed.reason());
        }
    }

    @Test
    void lintsNoStateTheFilesHaveLeft(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        List<String> answered = new ArrayList<>();
        new PreviewLint(
            new ProjectRepository(workspace), project.document(), IsolatedAccount.configured(), answered::add
        ).linted(project.rendered(new UpdateRequest(1, FileDigests.of(Map.of(WorkerProject.DOCUMENT, "0123")))));
        assertEquals(List.of(), answered);
    }

    /*
     * The parse handed over is of the document with two spaces between its sentences, while the files
     * stand in the state the request names, which holds one space. Only a lint reading the parse it was
     * handed reports the spacing, because a lint parsing the files again reads the single space.
     */
    @Test
    void lintsTheParseItsRenderingMadeRatherThanParsingTheFilesAgain(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        UpdateRequest request = new UpdateRequest(1, FileDigests.read(workspace, List.of(WorkerProject.DOCUMENT)));
        project.written(WorkerProject.DOCUMENT, TEXT.replace("first section.", "first section.  It ends."));
        RenderedState spaced = project.rendered(request);
        project.written(WorkerProject.DOCUMENT, TEXT);
        List<String> answered = new ArrayList<>();
        new PreviewLint(
            new ProjectRepository(workspace), project.document(), IsolatedAccount.configured(), answered::add
        ).linted(spaced);
        Linted linted = assertInstanceOf(Linted.class, WorkerAnswer.of(answered.getFirst()));
        assertTrue(
            linted.findings().valueStream().anyMatch(
                finding -> "Convention.SentenceSpacing".equals(finding.path("rule").asString())
            ),
            linted.findings().toString()
        );
    }

    @Test
    void refusesALineHoldingNoRequest(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        PreviewWorker worker = new PreviewWorker(
            project.document(), IsolatedAccount.configured(), PATIENCE, new ArrayList<String>()::add
        );
        assertThrows(
            FailedRunException.class, () -> worker.served(new BufferedReader(new StringReader("not a request\n")))
        );
    }

    private static int paragraphPosition(JsonNode marks) {
        return IntStream.range(0, marks.size())
            .filter(
                index -> WorkerProject.DOCUMENT.equals(marks.get(index).get(0).asString()) && marks.get(index).get(1)
                    .asInt() == PARAGRAPH_LINE
            ).findFirst()
            .orElse(-1);
    }

    /*
     * The worker serving requests on a thread of its own, reading them from a real pipe and writing its
     * answers where the test reads them, the way the host and the worker meet across their pipes.
     */
    private record Served(WorkerProject project, BufferedWriter requests, BlockingQueue<String> answers, Thread serving)
                         implements AutoCloseable {

        @SneakyThrows
        static Served by(WorkerProject project) {
            Pipe pipe = Pipe.open();
            BlockingQueue<String> answers = new LinkedBlockingQueue<>();
            PreviewWorker worker = new PreviewWorker(
                project.document(), IsolatedAccount.configured(), PATIENCE, answers::add
            );
            Thread serving = Thread.ofVirtual().start(() -> served(worker, pipe.source()));
            BufferedWriter requests = new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(pipe.sink()), StandardCharsets.UTF_8)
            );
            return new Served(project, requests, answers, serving);
        }

        @SneakyThrows
        private static void served(PreviewWorker worker, Pipe.SourceChannel source) {
            try (
                BufferedReader reading = new BufferedReader(
                    new InputStreamReader(Channels.newInputStream(source), StandardCharsets.UTF_8)
                )
            ) {
                worker.served(reading);
            }
        }

        void asked(long update) {
            this.asked(
                new UpdateRequest(update, FileDigests.read(this.project().root(), List.of(WorkerProject.DOCUMENT)))
            );
        }

        @SneakyThrows
        void asked(UpdateRequest request) {
            this.requests().write(request.line());
            this.requests().newLine();
            this.requests().flush();
        }

        @SneakyThrows
        WorkerAnswer answer() {
            String line = this.answers().poll(WAIT_SECONDS, TimeUnit.SECONDS);
            assertNotNull(line, "The worker answered nothing in time");
            return WorkerAnswer.of(line);
        }

        @Override
        @SneakyThrows
        public void close() {
            this.requests().close();
            this.serving().join(Duration.ofSeconds(WAIT_SECONDS));
        }
    }
}
