package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.foreign.SymbolLookup;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

/*
 * What the terminal a run was started from accepts. The environment is stated by the test rather than
 * read from the machine it runs on, and so is the answer about each stream, so both readings are
 * observable wherever this runs.
 */
class TerminalTest {

    private static final int STANDARD_OUTPUT = 1;

    private static final int STANDARD_ERROR = 2;

    /*
     * The two streams go separate places. A run whose output is redirected into a file and whose
     * diagnostics still reach the person owes plain text to the file and color to the person, and a
     * run piped into a pager owes the opposite.
     */
    @Test
    void answersForEachStreamOnItsOwn() {
        Terminal read = Terminal.decided(stated(Map.of()), descriptor -> descriptor == STANDARD_ERROR);
        assertFalse(read.outputColored());
        assertTrue(read.diagnosticsColored());
    }

    @Test
    void answersForBothStreamsOfATerminalRun() {
        Terminal read = Terminal.decided(stated(Map.of()), TerminalTest::attached);
        assertTrue(read.outputColored());
        assertTrue(read.diagnosticsColored());
    }

    @Test
    void refusesColorWhereNoColorIsSet() {
        Terminal read = Terminal.decided(stated(Map.of("NO_COLOR", "1")), TerminalTest::attached);
        assertFalse(read.outputColored());
        assertFalse(read.diagnosticsColored());
    }

    /*
     * An empty NO_COLOR states nothing, which is what the convention behind the variable says of it.
     */
    @Test
    void readsAnEmptyNoColorAsStatingNothing() {
        assertTrue(Terminal.decided(stated(Map.of("NO_COLOR", "")), TerminalTest::attached).outputColored());
    }

    @Test
    void demandsColorWhereClicolorForceIsSet() {
        Terminal read = Terminal.decided(stated(Map.of("CLICOLOR_FORCE", "1")), TerminalTest::redirected);
        assertTrue(read.outputColored());
        assertTrue(read.diagnosticsColored());
    }

    @Test
    void readsClicolorForceOfZeroAsNoDemandAtAll() {
        assertFalse(
            Terminal.decided(stated(Map.of("CLICOLOR_FORCE", "0")), TerminalTest::redirected).outputColored()
        );
    }

    @Test
    void refusesColorWhereClicolorIsTurnedOff() {
        assertFalse(Terminal.decided(stated(Map.of("CLICOLOR", "0")), TerminalTest::attached).outputColored());
    }

    @Test
    void refusesColorAtADumbTerminal() {
        assertFalse(Terminal.decided(stated(Map.of("TERM", "dumb")), TerminalTest::attached).outputColored());
    }

    /*
     * What the environment states outranks what the streams are, in both directions: a refusal stands
     * over a terminal that would have taken color, and a demand stands over a redirected stream.
     */
    @Test
    void letsWhatTheEnvironmentStatesStandOverWhatTheStreamsAre() {
        assertFalse(Terminal.decided(stated(Map.of("NO_COLOR", "1")), TerminalTest::attached).outputColored());
        assertTrue(Terminal.decided(stated(Map.of("CLICOLOR_FORCE", "1")), TerminalTest::redirected).outputColored());
    }

    @Test
    void writesPlainTextWhereItIsToldTo() {
        assertFalse(Terminal.plain().outputColored());
        assertFalse(Terminal.plain().diagnosticsColored());
    }

    /*
     * Reading the environment and the C library of the running process reaches an answer rather than
     * stopping, and reaches the same answer every time it is asked.
     */
    @Test
    void answersAboutTheRunningProcessWithoutStopping() {
        assertEquals(Terminal.detected(), Terminal.detected());
    }

    /*
     * A system whose C library carries no such call reports no terminal at all, which is the answer
     * that writes plain text and draws no progress.
     */
    @Test
    void readsNoTerminalWhereTheLibraryCarriesNoAnswer() {
        SymbolLookup empty = _ -> Optional.empty();
        assertFalse(AttachedStream.of(empty).test(STANDARD_OUTPUT));
        assertFalse(AttachedStream.of(empty).test(STANDARD_ERROR));
    }

    /*
     * The call answers with one for a stream attached to a terminal and with zero for every other
     * answer it can give, which is what the C library it is read from states of it.
     */
    @Test
    void readsTheAnswerTheCallGivesForEachStream() {
        assertTrue(new AttachedStream(_ -> 1).test(STANDARD_OUTPUT));
        assertFalse(new AttachedStream(_ -> 0).test(STANDARD_OUTPUT));
        assertFalse(new AttachedStream(_ -> -1).test(STANDARD_ERROR));
    }

    @Test
    void readsTheLibraryOfTheRunningProcessWithoutStopping() {
        IntPredicate reached = AttachedStream.reached();
        assertEquals(reached.test(STANDARD_OUTPUT), AttachedStream.reached().test(STANDARD_OUTPUT));
    }

    private static Function<String, Optional<String>> stated(Map<String, String> variables) {
        return name -> Optional.ofNullable(variables.get(name));
    }

    /*
     * The answers a stream of the run gives about itself. Every descriptor of a process is a positive
     * number, so one answer holds for both streams and the other holds for neither.
     */
    private static boolean attached(int descriptor) {
        return descriptor > 0;
    }

    private static boolean redirected(int descriptor) {
        return descriptor < 0;
    }
}
