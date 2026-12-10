package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ExitCodeTest {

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
}
