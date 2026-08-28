package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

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
