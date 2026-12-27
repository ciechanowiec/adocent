package eu.ciechanowiec.adocent.host.guarded.ignore;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * Only a .gitignore below the root that re-includes a probe is out of reach of the root file. Every
 * other source of a decision is overridden by a pattern appended to the root .gitignore.
 */
class UnmetPatternTest {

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
    void findsOnlyANestedReincludingFileOutOfReachOfTheRoot(
        String source, String pattern, boolean below, @TempDir Path workspace
    ) {
        UnmetPattern unmet = new UnmetPattern(
            new IgnoredPattern("*", "probe"),
            new IgnoreDecision(source, "1", pattern, "probe")
        );
        assertEquals(below, unmet.decidedBelowRootOf(new ProjectRepository(workspace)));
    }

    /*
     * Git names the file from the top of its repository, so for a project in docs/ only a file further
     * down than docs/.gitignore is out of reach.
     */
    @ParameterizedTest
    @CsvSource(
        {
            ".gitignore,false", "docs/.gitignore,false", "docs/.idea/.gitignore,true", "manual/.idea/.gitignore,false"
        }
    )
    @SneakyThrows
    void measuresTheReachFromTheRootOfAProjectBelowTheTop(String source, boolean below, @TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(".git"));
        UnmetPattern unmet = new UnmetPattern(
            new IgnoredPattern("*", "probe"), new IgnoreDecision(source, "1", "!probe", "probe")
        );
        assertEquals(below, unmet.decidedBelowRootOf(new ProjectRepository(workspace.resolve("docs"))));
    }
}
