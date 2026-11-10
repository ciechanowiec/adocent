package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Git as the side of the container boundary a run is on offers it.
 *
 * <p>The initialization command is the one that calls Git on the host, because creating a repository and
 * committing to it are done under the identity of the person at the host, and the runtime image is
 * given neither their identity nor their home directory. Inside the image the same program answers
 * the preflight of a lint run and the committed-source evidence its rules read.
 *
 * <p>What a call reports on standard error is written to a file rather than read from a pipe, so a
 * program Git starts on its own behalf and that keeps the stream open, such as a signing agent, does
 * not hold the run until the wait runs out. Standard input is read from a file, empty unless a
 * question carries input, so a hook reading it meets its end rather than waiting for good.
 *
 * @param program     the name or path of the program that is Git
 * @param environment the variables every call sets over the ones the run inherited
 */
public record GitProgram(String program, Map<String, String> environment) {

    private static final String PROGRAM = "git";

    /**
     * Copies the variables so that the program states the environment it was given.
     */
    public GitProgram {
        environment = Map.copyOf(environment);
    }

    /**
     * Gives the Git found on the path of the run, with the given variables set over the inherited ones.
     *
     * @param environment the variables every call sets over the ones the run inherited
     */
    public GitProgram(Map<String, String> environment) {
        this(PROGRAM, environment);
    }

    /**
     * Gives Git with the environment the run inherited and nothing set over it.
     *
     * @return the program as the run found it
     */
    public static GitProgram inherited() {
        return new GitProgram(Map.of());
    }

    @Override
    public Map<String, String> environment() {
        return Map.copyOf(this.environment);
    }

    /**
     * Stops the run unless Git can be started at all.
     *
     * @param directory the directory the program is started in
     * @throws FailedRunException when no Git program answers
     */
    public void verifiedAvailable(Path directory) {
        this.required(directory, "Git did not answer", List.of("--version"));
    }

    /**
     * Asks Git one question and accepts no answer but success.
     *
     * @param directory the directory the question is about
     * @param failure   the sentence a refusal is reported with, before what Git said
     * @param arguments the arguments that follow the directory
     * @return what Git answered
     * @throws FailedRunException when Git returns anything other than success
     */
    public GitReply required(Path directory, String failure, List<String> arguments) {
        GitReply reply = this.answer(directory, arguments);
        if (reply.code() != 0) {
            throw new FailedRunException("%s: %s".formatted(failure, reply.reason()));
        }
        return reply;
    }

    /**
     * Asks Git one question about a directory.
     *
     * @param directory the directory the question is about
     * @param arguments the arguments that follow the directory
     * @return what Git answered, whatever its exit code
     * @throws FailedRunException when Git cannot be started or does not answer in time
     */
    public GitReply answer(Path directory, List<String> arguments) {
        return this.answer(directory, arguments, "");
    }

    /**
     * Asks Git one question about a directory and gives it what it reads on standard input.
     *
     * <p>The input is read from a file rather than written to a pipe, so a call answering while it is
     * still being asked never waits on a reader that is itself waiting to write.
     *
     * @param directory the directory the question is about
     * @param arguments the arguments that follow the directory
     * @param input     what Git reads on standard input
     * @return what Git answered, whatever its exit code
     * @throws FailedRunException when Git cannot be started or does not answer in time
     */
    public GitReply answer(Path directory, List<String> arguments, String input) {
        GitTranscript transcript = this.asked(directory, arguments, input);
        try {
            return transcript.reply();
        } catch (CharacterCodingException exception) {
            throw unanswered(exception);
        }
    }

    private GitTranscript asked(Path directory, List<String> arguments, String input) {
        try {
            return this.transcript(List.of(), directory, arguments, input);
        } catch (IOException exception) {
            throw unanswered(exception);
        }
    }

    private static FailedRunException unanswered(IOException exception) {
        return new FailedRunException("Git did not answer: %s".formatted(exception.getMessage()), exception);
    }

    /**
     * Asks Git one question and keeps every byte of its answer, leaving a failed call to the caller.
     *
     * @param options   the options that precede the directory and so apply to Git as a whole
     * @param directory the directory the question is about
     * @param arguments the arguments that follow the directory
     * @param input     what Git reads on standard input
     * @return what Git wrote, whatever its exit code
     * @throws FailedRunException   when Git cannot be started
     * @throws IOException          when the input cannot be written, or the answer cannot be read or
     *                              waited for in time
     * @throws UncheckedIOException when no file can be created for the call
     */
    public GitTranscript transcript(
        List<String> options, Path directory, List<String> arguments, String input
    ) throws IOException {
        List<String> command = Stream.of(
            Stream.of(this.program()), options.stream(), Stream.of("-C", directory.toString()), arguments.stream()
        ).flatMap(Function.identity()).toList();
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().putAll(this.environment);
        Path given = temporary();
        Path errors = temporary();
        try {
            Files.writeString(given, input);
            builder.redirectInput(given.toFile());
            builder.redirectError(errors.toFile());
            ExternalAnswer answer = new ExternalCall(started(builder)).answered();
            return new GitTranscript(answer, ByteBuffer.wrap(Files.readAllBytes(errors)));
        } finally {
            deleted(given);
            deleted(errors);
        }
    }

    private static Path temporary() {
        try {
            return Files.createTempFile("adocent-git-", ".txt");
        } catch (IOException exception) {
            throw new UncheckedIOException("Creating a file for a call of Git failed", exception);
        }
    }

    /*
     * The file only ever held what one call of Git read or said, and the answer of that call is what
     * the run reports, so a file that cannot be removed says nothing over it.
     */
    private static void deleted(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException _) {
            // The answer of the call is what the run reports.
        }
    }

    private static Process started(ProcessBuilder builder) {
        try {
            return builder.start();
        } catch (IOException exception) {
            throw new FailedRunException(
                "Git is not available on this machine. Install Git and run adocent again", exception
            );
        }
    }
}
