package eu.ciechanowiec.adocent.host.guarded;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * The expected answers are those of the reference implementations of EditorConfig in Python and
 * JavaScript, apart from the escaped brace, which only the second of them reads, and the backwards
 * range, which neither gives a meaning.
 */
class EditorPatternTest {

    private static final String ROOT = "README.adoc";

    private static final String NESTED = "docs/manual.adoc";

    @ParameterizedTest
    @CsvSource(
        delimiter = ';',
        value = {
            "*.adoc; true; true",
            "/*.adoc; true; false",
            "**/*.adoc; true; true",
            "/**/*.adoc; true; true",
            "docs/**; false; true",
            "docs/**/*.adoc; false; true",
            "docs/manual.????; false; true",
            "docs?manual.adoc; false; false",
            "{README,{manual,x}}.adoc; true; true",
            "{*.md,*.txt}; false; false",
            "{*.adoc}; false; false",
            "{README,manual.adoc; false; false",
            "\\{README,manual\\}.adoc; false; false",
            "[Rm]*.adoc; true; true",
            "[!R]*.adoc; false; true",
            "[R*.adoc; false; false",
            "[z-a]*.adoc; false; false",
            "[-R]*.adoc; true; false",
            "docs{/**,x}; false; true"
        }
    )
    void appliesToTheFilesItNames(String glob, boolean root, boolean nested) {
        EditorPattern pattern = new EditorPattern(glob);
        assertEquals(root, pattern.matches(ROOT));
        assertEquals(nested, pattern.matches(NESTED));
    }

    /*
     * Each of these patterns would keep a matcher that tries one way after another busy for hours, or
     * would exhaust the stack of one that follows every brace.
     */
    @ParameterizedTest
    @CsvSource({"**, 12, !", "**?, 14, !", "'{**,**}', 140, x", "{, 1024, ''", "'{a,', 340, }", "[, 1024, ''"})
    void answersAtOnceForAPatternMadeToKeepItBusy(String part, int times, String end) {
        EditorPattern pattern = new EditorPattern(part.repeat(times) + end);
        assertFalse(
            assertTimeoutPreemptively(
                Duration.ofSeconds(5), () -> pattern.matches(".adocent/resources/conversion/theme.yml")
            )
        );
    }

    @ParameterizedTest
    @CsvSource({"1024, true", "1025, false"})
    void readsAPatternUpToTheLengthTheSpecificationAsksFor(int length, boolean read) {
        String glob = "*".repeat(length - ROOT.length()) + ROOT;
        assertEquals(read, new EditorPattern(glob).matches(ROOT));
    }
}
