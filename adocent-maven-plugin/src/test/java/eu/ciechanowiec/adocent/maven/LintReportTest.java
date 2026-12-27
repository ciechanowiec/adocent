package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LintReportTest {

    @ParameterizedTest
    @CsvSource(
        {
            "0, No findings in README.adoc, false, false",
            "1, 7 findings in README.adoc, true, false",
            "1, '', false, true",
            "2, '', false, true",
            "137, '', false, true"
        }
    )
    void tellsADocumentWithAnErrorFromARunThatDidNotFinish(
        int code, String output, boolean faulty, boolean unfinished
    ) {
        LintReport report = new LintReport("README.adoc", new ProcessEnding(code, output, ""));
        assertEquals(faulty, report.faulty());
        assertEquals(unfinished, report.unfinished());
    }
}
