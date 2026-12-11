package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.Outcome;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The conversion command run over the specification of this project.
 *
 * <p>The run is made as the copy inside the runtime image makes it, so all three formats are produced
 * inside this process, the DOCX by the writer adocent carries, and each is read here. What the DOCX
 * of the specification holds is read in {@code SpecificationDocxTest} beside the conversion it
 * belongs to.
 */
class SpecificationConversionTest {

    private static final String CONVERT = "convert";

    private static final String FORMAT = "--to";

    /*
     * The complete manual includes the shipped catalogs and spans hundreds of pages. Its PDF export
     * takes about one minute on a developer machine and three on a hosted CI runner, which leaves
     * the three minutes of the whole-document lint checks no headroom. This test establishes
     * successful export rather than rendering speed, so each format gets six minutes.
     */
    @ParameterizedTest
    @ValueSource(strings = {"html", "pdf", "docx"})
    @Timeout(value = 6, unit = TimeUnit.MINUTES)
    @SneakyThrows
    void producesTheRequestedOutputBesideTheSpecification(String format, @TempDir Path workspace) {
        SpecificationRun run = SpecificationRun.over(workspace);
        Outcome completion = run.performed(
            CONVERT, SpecificationRun.SPECIFICATION, FORMAT, format
        );
        assertTrue(completion.finished(), completion.written());
        Path produced = run.output(format);
        assertTrue(Files.isRegularFile(produced), completion.written());
        assertTrue(Files.size(produced) > 0, completion.written());
    }
}
