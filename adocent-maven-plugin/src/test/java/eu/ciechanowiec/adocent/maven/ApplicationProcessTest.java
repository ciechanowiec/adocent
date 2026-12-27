package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ApplicationProcessTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String LINT = "lint";

    private static final String INIT = "adocent init";

    /*
     * Java ends with the exit code 1 when it finds no application to start, which is also the exit code of
     * a lint that found an error.
     */
    @Test
    void readsAnApplicationThatCannotStartAsARunThatDidNotFinish(@TempDir Path directory) {
        LintReport report = new LintReport(
            DOCUMENT,
            new ApplicationProcess(directory.resolve("absent.jar").toString(), directory, INIT).ended(LINT, DOCUMENT)
        );
        assertEquals(1, report.ending().code());
        assertTrue(report.unfinished());
        assertFalse(report.faulty());
        assertTrue(
            report.ending().diagnostics().contains("eu.ciechanowiec.adocent.cli.Adocent"), report.ending().diagnostics()
        );
    }

    @Test
    void refusesADirectoryThatDoesNotExist(@TempDir Path directory) {
        ApplicationProcess process = new ApplicationProcess("absent.jar", directory.resolve("absent"), INIT);
        assertThrows(UncheckedIOException.class, () -> process.ended(LINT, DOCUMENT));
    }
}
