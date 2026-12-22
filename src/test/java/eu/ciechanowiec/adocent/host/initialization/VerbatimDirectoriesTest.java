package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An archived export keeps the identical files it came with, and every other directory of sources
 * still refuses them.
 */
class VerbatimDirectoriesTest {

    private static final String SOURCES = ".adocent/resources/sources";

    private static final String EXPORT = SOURCES + "/export";

    private static final String NAMING_EXPORT = "sources:\n  verbatimDirectories: [" + EXPORT + "]\n";

    private static final String SETTING = "sources.verbatimDirectories";

    @ParameterizedTest
    @ValueSource(strings = {EXPORT, EXPORT + "/public/css"})
    void allowsIdenticalSiblingsInAndBelowANamedDirectory(String relative, @TempDir Path root) {
        initialized(root);
        twins(root, relative);
        assertRefused(root, relative + "/a.css and " + relative + "/b.css hold identical bytes");
        configured(root, NAMING_EXPORT);
        assertDoesNotThrow(() -> verified(root));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {SOURCES, SOURCES + "/exported", SOURCES + "/other/export", ".adocent/resources/visuals/export"}
    )
    void stillRefusesIdenticalSiblingsElsewhere(String relative, @TempDir Path root) {
        initialized(root);
        twins(root, EXPORT);
        twins(root, relative);
        configured(root, NAMING_EXPORT);
        assertRefused(root, relative + "/a.css and " + relative + "/b.css hold identical bytes");
    }

    @Test
    void passesOverEveryNamedDirectory(@TempDir Path root) {
        initialized(root);
        String second = SOURCES + "/package 2.0";
        twins(root, EXPORT);
        twins(root, second);
        configured(root, "sources:\n  verbatimDirectories:\n    - " + EXPORT + "\n    - " + second + "\n");
        assertDoesNotThrow(() -> verified(root));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "sources: {}\n", "sources:\n  verbatimDirectories: []\n"})
    void namesNoDirectoryByDefault(String configuration, @TempDir Path root) {
        initialized(root);
        configured(root, configuration);
        assertEquals(List.of(), VerbatimDirectories.in(new ProjectRepository(root)).paths());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "text", "null", "true", "{}", "[1]", "['']", "[" + SOURCES + "]", "[" + SOURCES + "/]",
            "[" + EXPORT + "/]", "[" + SOURCES + "/../visuals]", "[" + SOURCES + "/./export]",
            "[" + SOURCES + "//export]", "[/" + EXPORT + "]", "[.adocent/resources/visuals/export]",
            "[" + EXPORT + ", " + EXPORT + "]"
        }
    )
    void refusesValuesTheSchemaRefuses(String value, @TempDir Path root) {
        initialized(root);
        configured(root, "sources:\n  verbatimDirectories: " + value + "\n");
        assertRefused(root, SETTING);
    }

    @Test
    @SneakyThrows
    void refusesANamedPathThatIsMissingOrNotADirectory(@TempDir Path root) {
        initialized(root);
        configured(root, NAMING_EXPORT);
        assertRefused(root, EXPORT + ", which is not a directory");
        Files.writeString(root.resolve(EXPORT), "a file\n");
        assertRefused(root, EXPORT + ", which is not a directory");
    }

    @Test
    @SneakyThrows
    void refusesANamedSymbolicLink(@TempDir Path root) {
        initialized(root);
        Path elsewhere = Files.createDirectory(root.resolve("elsewhere"));
        Files.createSymbolicLink(root.resolve(EXPORT), elsewhere);
        configured(root, NAMING_EXPORT);
        assertRefused(root, "Project path safety rejected");
    }

    private static void assertRefused(Path root, String expected) {
        FailedRunException failure = assertThrows(FailedRunException.class, () -> verified(root));
        String message = String.valueOf(failure.getMessage());
        assertTrue(message.contains(expected), message);
    }

    private static void initialized(Path root) {
        new Initialization(root, IsolatedAccount.configured()).performed();
    }

    private static void verified(Path root) {
        new ProjectStructure(new ProjectRepository(root)).verified();
    }

    @SneakyThrows
    private static void twins(Path root, String relative) {
        Path directory = Files.createDirectories(root.resolve(relative));
        Files.writeString(directory.resolve("a.css"), "body {}\n");
        Files.writeString(directory.resolve("b.css"), "body {}\n");
    }

    @SneakyThrows
    private static void configured(Path root, String configuration) {
        Files.writeString(
            root.resolve(ConfigurationFile.PATH), "version: " + new JarVersion().reported() + "\n" + configuration
        );
    }
}
