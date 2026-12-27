package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Git as the account a run works for offers it.
 *
 * <p>The initialization command creates a repository and commits to it under the identity of the
 * person running it. The same program answers the preflight of a lint run and the committed-source
 * evidence its rules read.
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

    private static final String NOWHERE = "/dev/null";

    private static final String SET = "1";

    /*
     * Git reads the configuration of the machine and of the account unless told not to, and takes
     * the ignore and attribute files of the account from where the account keeps its configuration
     * even when that configuration is not read, so both are named as nowhere as well. The repository
     * that a partial clone left without some of its objects fetches them when asked about them,
     * which a run that reaches no network must not ask for either. A Git older than the variable that
     * forbids the fetch ignores it, so no transport is allowed as well. A repository can name a program
     * as its transport, under any name, and an empty list allows the transport with the empty name. The
     * one name allowed is therefore made anew in each run, so no repository can hold it.
     *
     * The repository itself may come from somebody the person does not trust. Its configuration can name
     * a program that watches the file system, which Git starts whenever it reads the index, so none is
     * started. A committed directory can also be laid out like the inside of a repository, with a
     * configuration of its own, so Git accepts no such directory as one.
     */
    private static final Map<String, String> DOCUMENTARY = Map.ofEntries(
        Map.entry("GIT_CONFIG_NOSYSTEM", SET),
        Map.entry("GIT_CONFIG_GLOBAL", NOWHERE),
        Map.entry("GIT_CONFIG_COUNT", "4"),
        Map.entry("GIT_CONFIG_KEY_0", "core.excludesFile"),
        Map.entry("GIT_CONFIG_VALUE_0", NOWHERE),
        Map.entry("GIT_CONFIG_KEY_1", "core.attributesFile"),
        Map.entry("GIT_CONFIG_VALUE_1", NOWHERE),
        Map.entry("GIT_CONFIG_KEY_2", "core.fsmonitor"),
        Map.entry("GIT_CONFIG_VALUE_2", "false"),
        Map.entry("GIT_CONFIG_KEY_3", "safe.bareRepository"),
        Map.entry("GIT_CONFIG_VALUE_3", "explicit"),
        Map.entry("GIT_NO_LAZY_FETCH", SET),
        Map.entry("GIT_ALLOW_PROTOCOL", "none-" + UUID.randomUUID())
    );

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

    /**
     * Gives this Git as a run that reads a writing project asks it: answering from the repository
     * alone.
     *
     * <p>A lint reads the configuration of the repository and nothing of the machine or of the account
     * it runs under. The configuration of an account can say which paths Git ignores and how it reads
     * their bytes, so a run that read it would reach verdicts that differ from one account to another,
     * and would read files of the account that lie outside the repository. Git is therefore told to
     * read neither the configuration of the machine nor that of the account, and neither of the files
     * an account keeps its ignored paths and attributes in by default.
     *
     * @return the program with the variables of a document run set over this program's own
     */
    public GitProgram documentary() {
        return new GitProgram(
            this.program,
            Stream.concat(
                this.environment.entrySet().stream().filter(variable -> !DOCUMENTARY.containsKey(variable.getKey())),
                DOCUMENTARY.entrySet().stream()
            ).collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue))
        );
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
