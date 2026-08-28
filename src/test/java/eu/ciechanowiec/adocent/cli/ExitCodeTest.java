package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ExitCodeTest {

    /*
     * A code no command of adocent ever returns, and one a run really ends on: it is what a shell
     * reports for a process the kernel killed for running out of memory.
     */
    private static final int UNRECOGNIZED = 137;

    @Test
    void reportsZeroWhenThePublicCommandCompleted() {
        assertEquals(0, ExitCode.COMPLETED.code());
    }

    @Test
    void reportsOneWhenLintingFoundAtLeastOneErrorFinding() {
        assertEquals(1, ExitCode.ERROR_FINDINGS.code());
    }

    @Test
    void reportsTwoWhenTheRunDidNotFinish() {
        assertEquals(2, ExitCode.FAILED.code());
    }

    @Test
    void carriesTheCodeAValueOfTheSchemeWasDeclaredWith() {
        assertEquals(Optional.of(ExitCode.ERROR_FINDINGS), ExitCode.carrying(1));
    }

    /*
     * A code the scheme does not carry is told apart from one it does, rather than only being clamped,
     * because a run that ends on such a code owes an operational diagnostic naming it.
     */
    @Test
    void carriesNoValueForACodeTheSchemeNeverReturns() {
        assertEquals(Optional.empty(), ExitCode.carrying(UNRECOGNIZED));
    }

    @Test
    void readsACodeTheSchemeNeverReturnsAsTheFailureExitCode() {
        assertEquals(ExitCode.FAILED, ExitCode.of(UNRECOGNIZED));
    }
}
