package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * Every call here goes to a real executable that the operating system starts, so what is proven is
 * what a process boundary really carried rather than what a stand-in reported. The wait for what a
 * call reported is the one exception: no real executable makes its own standard error unreadable or
 * interrupts the host, so that wait is handed readings that fail on purpose.
 */
class DockerProcessTest {

    private static final int CONTAINER_CODE = 7;

    private static final int SUCCESS = 0;

    private static final int REFUSAL = 1;

    private static final String VERSION = "version";

    private static final String RUN = "run";

    private static final String ABSENT = "/nonexistent/docker-that-is-not-installed";

    private static final String UNREADABLE = "Reading what Docker said failed";

    /*
     * Enough repetitions to write more than the buffer a pipe holds, which on every supported
     * host is well under a megabyte.
     */
    private static final int BEYOND_ONE_PIPE = 200_000;

    @Test
    void keepsTheArgumentsItWasGivenWhenTheListItWasGivenChangesAfterwards() {
        List<String> given = new ArrayList<>(List.of("docker", VERSION));
        DockerProcess call = new DockerProcess(given);
        given.clear();
        assertEquals(List.of("docker", VERSION), call.arguments());
    }

    @Test
    void handsOutNoArgumentListACallerCanChange() {
        List<String> handed = new DockerProcess(List.of("docker")).arguments();
        assertThrows(UnsupportedOperationException.class, handed::clear);
    }

    @Test
    void readsWhatAWatchedCallSaidAndTheCodeItReturned(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        DockerReport report = new DockerProcess(List.of(docker.executable().toString(), VERSION))
            .watched()
            .orElseThrow();
        assertEquals(SUCCESS, report.code());
        assertEquals("99.9.9", report.text().strip());
    }

    @Test
    void readsWhatARefusedCallSaidOnStandardErrorAsWell(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.refusing(directory, "permission denied");
        DockerReport report = new DockerProcess(List.of(docker.executable().toString(), VERSION))
            .watched()
            .orElseThrow();
        assertEquals(REFUSAL, report.code());
        assertEquals("permission denied", report.text().strip());
    }

    @Test
    void handsTheWatchedCallTheArgumentsItWasGiven(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        new DockerProcess(List.of(docker.executable().toString(), VERSION, "--format")).watched();
        assertEquals(List.of(VERSION, "--format"), docker.recorded());
    }

    @Test
    void answersThatAWatchedCallCannotBeMadeAtAllWhenTheExecutableIsMissing() {
        assertEquals(Optional.empty(), new DockerProcess(List.of(ABSENT, VERSION)).watched());
    }

    @Test
    void returnsTheExitCodeOfACapturedCallUnchanged(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        DockerProcess call = new DockerProcess(List.of(docker.executable().toString(), RUN));
        assertEquals(CONTAINER_CODE, call.captured().code());
    }

    /*
     * Both streams of the container are read, and neither is read into the other. What the copy of
     * adocent inside the image produced is the answer the host renders, and what it reported is the
     * diagnostic the host passes on, so a run that mixed them would render a diagnostic as an answer.
     */
    @Test
    void readsWhatACapturedCallProducedApartFromWhatItReported(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.answering(
            directory, SUCCESS, "[]", "the run said something"
        );
        CapturedCall captured = new DockerProcess(List.of(docker.executable().toString(), RUN))
            .captured();
        assertEquals("[]", captured.output().strip());
        assertEquals("the run said something", captured.diagnostics().strip());
    }

    /*
     * A container answering with more than a pipe holds is read to its end. Reading one stream only
     * after the other had finished would stop here, with the container blocked on the stream nothing
     * is reading and the host blocked on the stream nothing is writing to.
     */
    @Test
    void readsAnAnswerLongerThanThePipeThatCarriesIt(@TempDir Path directory) {
        String produced = "answer".repeat(BEYOND_ONE_PIPE);
        RecordingDocker docker = RecordingDocker.answering(
            directory, SUCCESS, produced, "reported".repeat(BEYOND_ONE_PIPE)
        );
        CapturedCall captured = new DockerProcess(List.of(docker.executable().toString(), RUN))
            .captured();
        assertEquals(produced, captured.output());
        assertEquals(produced.length(), captured.output().length());
    }

    @Test
    void reportsACapturedCallThatCannotBeStarted() {
        DockerProcess call = new DockerProcess(List.of(ABSENT, RUN));
        FailedRunException failure = assertThrows(FailedRunException.class, call::captured);
        assertEquals("The Docker call could not be started", failure.getMessage());
    }

    @Test
    void callsTheExecutableWithoutACommandShell(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        String unexpanded = "*; echo injected";
        new DockerProcess(List.of(docker.executable().toString(), RUN, unexpanded)).captured();
        assertTrue(docker.recorded().contains(unexpanded));
    }

    @Test
    void keepsTheSentenceAFailedReadOfTheReportStated() {
        FutureTask<String> diagnostics = new FutureTask<>(DockerProcessTest::unreadable);
        diagnostics.run();
        FailedRunException raised = assertThrows(FailedRunException.class, () -> DockerProcess.reported(diagnostics));
        assertEquals(UNREADABLE, raised.getMessage());
    }

    @Test
    void namesTheReportAsUnreadableWhenItsReadingStoppedOnAnythingElse() {
        FutureTask<String> diagnostics = new FutureTask<>(DockerProcessTest::broken);
        diagnostics.run();
        FailedRunException raised = assertThrows(FailedRunException.class, () -> DockerProcess.reported(diagnostics));
        assertEquals("Reading what Docker reported failed", raised.getMessage());
    }

    @Test
    void stopsTheRunWhenTheWaitForTheReportIsInterruptedAndKeepsTheInterruption() {
        FutureTask<String> diagnostics = new FutureTask<>(() -> UNREADABLE);
        Thread.currentThread().interrupt();
        FailedRunException raised = assertThrows(FailedRunException.class, () -> DockerProcess.reported(diagnostics));
        assertTrue(Thread.interrupted());
        assertEquals("Waiting for what Docker reported was interrupted", raised.getMessage());
    }

    private static String unreadable() {
        throw new FailedRunException(UNREADABLE);
    }

    private static String broken() {
        throw new IllegalStateException(UNREADABLE);
    }
}
