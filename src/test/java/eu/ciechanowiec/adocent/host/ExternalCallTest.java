package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutionException;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * How a call of an external tool ends, and what a caller is told when it does not.
 *
 * The tools stood in for here are the shell utilities of this machine, because what is under test is
 * the waiting rather than anything a particular tool says: one utility answers at once and one is
 * asked to say nothing for longer than the call is waited for, which is the shape of a tool that has
 * stopped making progress over a document.
 */
class ExternalCallTest {

    private static final Duration BRIEF = Duration.ofMillis(200);

    private static final Duration TERMINATION = Duration.ofSeconds(2);

    private static final Duration COMPLETION = Duration.ofSeconds(5);

    private static final int BINARY_REPETITIONS = 131_072;

    @Test
    @SneakyThrows
    void readsBackWhatACallSaidAndTheCodeItEndedWith() {
        ExternalAnswer answer = started(List.of("printf", "%s", "what the tool answered")).answered();
        assertEquals("what the tool answered", answer.text());
        assertEquals(0, answer.code());
    }

    @Test
    @SneakyThrows
    void readsTheCodeOfACallThatRefusedWhatItWasHanded() {
        assertEquals(1, started(List.of("false")).answered().code());
    }

    @Test
    @SneakyThrows
    void readsBinaryOutputBeyondPipeCapacityBeforeAskingForTheExitCode(@TempDir Path root) {
        byte[] expected = HexFormat.of().parseHex("00ff0180807f0aff".repeat(BINARY_REPETITIONS));
        Path output = Files.write(root.resolve("output.bin"), expected);
        ExternalAnswer answer = started(List.of("cat", output.toString())).answered();
        assertArrayEquals(expected, answer.bytes());
        assertEquals(0, answer.code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"exec sleep 10", "printf partial; exec sleep 10", "exec 1>&-; exec sleep 10"})
    @SneakyThrows
    void boundsReadingThenWaitingWhetherOrNotTheToolClosesItsOutput(String command) {
        ExternalCall call = new ExternalCall(new ProcessBuilder("sh", "-c", command).start(), BRIEF);
        IOException failure = assertTimeout(COMPLETION, () -> assertThrows(IOException.class, call::answered));
        assertTrue(String.valueOf(failure.getMessage()).contains("timed out"));
        assertTrue(call.started().waitFor(TERMINATION));
        assertFalse(call.started().isAlive());
    }

    @Test
    @SneakyThrows
    void preservesOutputAndNonzeroExitCodes() {
        ExternalAnswer answer = started(List.of("sh", "-c", "printf refusal; exit 1")).answered();
        assertEquals("refusal", answer.text());
        assertEquals(1, answer.code());
    }

    @Test
    @SneakyThrows
    void terminatesTheProcessWhenItsOutputCannotBeRead() {
        ExternalCall call = started(List.of("sleep", "10"));
        call.started().getInputStream().close();
        IOException failure = assertTimeout(COMPLETION, () -> assertThrows(IOException.class, call::answered));
        ExecutionException reading = assertInstanceOf(ExecutionException.class, failure.getCause());
        assertInstanceOf(IOException.class, reading.getCause());
        assertTrue(call.started().waitFor(TERMINATION));
        assertFalse(call.started().isAlive());
    }

    @Test
    @SneakyThrows
    void preservesInterruptionAndTerminatesTheProcessDuringOutputReading() {
        ExternalCall call = started(List.of("sleep", "10"));
        Thread.currentThread().interrupt();
        try {
            IOException failure = assertThrows(IOException.class, call::answered);
            assertInstanceOf(InterruptedException.class, failure.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            assertTrue(Thread.interrupted());
        }
        assertTrue(call.started().waitFor(TERMINATION));
        assertFalse(call.started().isAlive());
    }

    @SneakyThrows
    private static ExternalCall started(List<String> command) {
        return new ExternalCall(new ProcessBuilder(command).start());
    }
}
