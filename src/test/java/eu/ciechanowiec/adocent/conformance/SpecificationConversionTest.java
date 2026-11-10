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
 * <p>Two of the three formats are produced inside this process and are read here. The third leaves
 * the process for Pandoc, so it is read where the run can be given a Pandoc that answers without a
 * host installation, in {@code SpecificationDocxTest} beside the conversion it belongs to.
 */
class SpecificationConversionTest {

    private static final String CONVERT = "convert";

    private static final String FORMAT = "--to";

    /*
     * The complete manual includes the shipped catalogs and spans hundreds of pages. This test
     * establishes successful export rather than rendering speed, so it shares the bounded allowance
     * of the whole-document lint checks.
     */
    @ParameterizedTest
    @ValueSource(strings = {"html", "pdf"})
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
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
