package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerAvailability;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.report.Console;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * The connection to a container of the runtime image that renders and lints for a preview.
 *
 * <p>The container starts the way every container command starts, except that its standard input and
 * standard output carry the exchange rather than the streams of the person who ran adocent. What it
 * writes to standard error is passed on as it arrives rather than after the container ends, because
 * the container runs for as long as the preview does.
 *
 * <p>Closing the connection closes the standard input of the container, which ends the copy of
 * adocent inside it, and the container is removed when it ends. The Docker call is ended once the
 * container has had its time to end, which does nothing to a call that already ended.
 */
public final class ContainerWorker implements WorkerChannel {

    private static final long PATIENCE_SECONDS = 10;

    private static final String NAME = "adocent-container-diagnostics";

    private final Process process;

    private final BufferedWriter requests;

    private final BufferedReader answers;

    private ContainerWorker(Process process) {
        this.process = process;
        this.requests = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        this.answers = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    /**
     * Starts the container.
     *
     * @param invocation the Docker invocation of the host
     * @param run        the container command together with the repository it works on
     * @param console    where what the container reports is passed on to
     * @return the connection to the started container
     * @throws FailedRunException when Docker can't serve the container or the call can't be started
     */
    public static ContainerWorker started(DockerInvocation invocation, ContainerRun run, Console console) {
        new DockerAvailability(invocation.docker()).obstruction().ifPresent(ContainerWorker::refused);
        try {
            Process process = new ProcessBuilder(invocation.argumentsFor(run)).start();
            Thread.ofVirtual().name(NAME).start(() -> passedOn(process.getErrorStream(), console));
            return new ContainerWorker(process);
        } catch (IOException exception) {
            throw new FailedRunException("The Docker call could not be started", exception);
        }
    }

    private static void refused(String obstruction) {
        throw new FailedRunException(obstruction);
    }

    @Override
    public boolean sent(String line) {
        try {
            this.requests.write(line);
            this.requests.newLine();
            this.requests.flush();
            return true;
        } catch (IOException _) {
            return false;
        }
    }

    @Override
    public BufferedReader answers() {
        return this.answers;
    }

    @Override
    public void close() {
        try {
            this.requests.close();
        } catch (IOException _) {
            // A container whose input can't be closed is ended below like one that doesn't end in time.
        }
        try {
            this.process.waitFor(Duration.ofSeconds(PATIENCE_SECONDS));
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } finally {
            this.process.destroyForcibly();
        }
    }

    /*
     * The stream ends when the container does, and a stream that breaks before that has nothing more
     * to pass on.
     */
    private static void passedOn(InputStream reported, Console console) {
        try (BufferedReader reading = new BufferedReader(new InputStreamReader(reported, StandardCharsets.UTF_8))) {
            reading.lines().filter(line -> !line.isBlank()).forEach(console::report);
        } catch (IOException | UncheckedIOException _) {
            // What the container reported up to the break has been passed on already.
        }
    }
}
