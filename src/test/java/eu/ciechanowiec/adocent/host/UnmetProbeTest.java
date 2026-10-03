package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * Only a .gitignore below the root that re-includes a probe is out of reach of the root file. Every
 * other source of a decision is overridden by a pattern appended to the root .gitignore.
 */
class UnmetProbeTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".idea/.gitignore|!workspace.xml|true",
            ".gitignore|!README.pdf|false",
            "/home/author/.gitignore|!README.pdf|false",
            ".git/info/exclude|!README.pdf|false",
            "docs/notes.txt|!README.pdf|false",
            ".idea/.gitignore|workspace.xml|false",
            "''|''|false"
        }
    )
    void findsOnlyANestedReincludingFileOutOfReachOfTheRoot(String source, String pattern, boolean below) {
        IgnoredPaths.Unmet unmet = new IgnoredPaths.Unmet(
            new IgnoredPattern("*", "probe"),
            new IgnoredPaths.Decision(source, "1", pattern, "probe")
        );
        assertEquals(below, unmet.decidedBelowRoot());
    }
}
