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
import java.util.Optional;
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
        ExternalCall call = started(List.of("printf", "%s", "what the tool answered"));
        try {
            assertEquals("what the tool answered", call.said());
            assertEquals(Optional.of(0), call.ended());
        } finally {
            call.discarded();
        }
    }

    @Test
    @SneakyThrows
    void readsTheCodeOfACallThatRefusedWhatItWasHanded() {
        ExternalCall call = started(List.of("false"));
        try {
            assertEquals(Optional.of(1), call.ended());
        } finally {
            call.discarded();
        }
    }

    @Test
    @SneakyThrows
    void readsBinaryOutputBeyondPipeCapacityBeforeAskingForTheExitCode(@TempDir Path root) {
        byte[] expected = HexFormat.of().parseHex("00ff0180807f0aff".repeat(BINARY_REPETITIONS));
        Path output = Files.write(root.resolve("output.bin"), expected);
        ExternalCall call = started(List.of("cat", output.toString()));
        try {
            assertArrayEquals(expected, call.bytes());
            assertEquals(Optional.of(0), call.ended());
        } finally {
            call.discarded();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"exec sleep 10", "printf partial; exec sleep 10", "exec 1>&-; exec sleep 10"})
    @SneakyThrows
    void boundsReadingThenWaitingWhetherOrNotTheToolClosesItsOutput(String command) {
        ExternalCall call = new ExternalCall(new ProcessBuilder("sh", "-c", command).start(), BRIEF);
        try {
            IOException failure = assertTimeout(
                COMPLETION,
                () -> assertThrows(
                    IOException.class,
                    () -> {
                        call.bytes();
                        call.ended();
                    }
                )
            );
            assertTrue(String.valueOf(failure.getMessage()).contains("timed out"));
            assertTrue(call.started().waitFor(TERMINATION));
            assertFalse(call.started().isAlive());
        } finally {
            call.discarded();
        }
    }

    @Test
    @SneakyThrows
    void preservesOutputAndNonzeroExitCodes() {
        ExternalCall call = started(List.of("sh", "-c", "printf refusal; exit 1"));
        try {
            assertEquals("refusal", call.said());
            assertEquals(Optional.of(1), call.ended());
        } finally {
            call.discarded();
        }
    }

    @Test
    @SneakyThrows
    void terminatesTheProcessWhenItsOutputCannotBeRead() {
        ExternalCall call = started(List.of("sleep", "10"));
        call.started().getInputStream().close();
        try {
            IOException failure = assertTimeout(COMPLETION, () -> assertThrows(IOException.class, call::bytes));
            ExecutionException reading = assertInstanceOf(ExecutionException.class, failure.getCause());
            assertInstanceOf(IOException.class, reading.getCause());
            assertTrue(call.started().waitFor(TERMINATION));
            assertFalse(call.started().isAlive());
        } finally {
            call.discarded();
        }
    }

    @Test
    @SneakyThrows
    void preservesInterruptionAndTerminatesTheProcessDuringOutputReading() {
        ExternalCall call = started(List.of("sleep", "10"));
        Thread.currentThread().interrupt();
        try {
            IOException failure = assertThrows(IOException.class, call::bytes);
            assertInstanceOf(InterruptedException.class, failure.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            assertTrue(Thread.interrupted());
            call.discarded();
        }
        assertTrue(call.started().waitFor(TERMINATION));
        assertFalse(call.started().isAlive());
    }

    /*
     * A call outliving the wait is the whole reason there is one. It is read as a call that answered
     * nothing, and ending it is what keeps a tool that stopped making progress from going on running
     * for as long as adocent does.
     */
    @Test
    @SneakyThrows
    void readsACallOutlivingTheWaitAsACallThatAnsweredNothing() {
        ExternalCall call = new ExternalCall(new ProcessBuilder("sleep", "30").start(), BRIEF);
        try {
            assertEquals(Optional.empty(), call.ended());
            assertTrue(call.started().isAlive());
        } finally {
            call.discarded();
        }
        assertTrue(call.started().waitFor(Duration.ofSeconds(10)));
        assertFalse(call.started().isAlive());
    }

    @SneakyThrows
    private static ExternalCall started(List<String> command) {
        return new ExternalCall(new ProcessBuilder(command).start());
    }
}
