package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LintProcessTest {

    private static final String DOCUMENT = "README.adoc";

    /*
     * Java ends with the exit code 1 when it finds no application to start, which is also the exit code of
     * a lint that found an error.
     */
    @Test
    void readsAnApplicationThatCannotStartAsARunThatDidNotFinish(@TempDir Path directory) {
        LintReport report = new LintProcess(directory.resolve("absent.jar").toString(), directory).linted(DOCUMENT);
        assertEquals(1, report.code());
        assertTrue(report.unfinished());
        assertFalse(report.faulty());
        assertTrue(report.diagnostics().contains("eu.ciechanowiec.adocent.cli.Adocent"), report.diagnostics());
    }

    @Test
    void refusesADirectoryThatDoesNotExist(@TempDir Path directory) {
        LintProcess process = new LintProcess("absent.jar", directory.resolve("absent"));
        assertThrows(UncheckedIOException.class, () -> process.linted(DOCUMENT));
    }
}
