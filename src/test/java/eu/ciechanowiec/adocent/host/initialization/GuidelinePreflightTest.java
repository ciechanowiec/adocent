package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GuidelinePreflightTest {

    private static final String ENGLISH = "README-guideline-writing.adoc";

    private static final String POLISH = "README-guideline-writing.pl.adoc";

    @ParameterizedTest
    @ValueSource(
        strings = {"", "guidelines: [en]\n", "guidelines: [pl]\n", "guidelines: [en, pl]\n", "guidelines: [pl, en]\n"}
    )
    void acceptsEverySynchronizedSelection(String selection, @TempDir Path root) {
        initialized(root, selection);
        assertDoesNotThrow(() -> new ControlledFiles(root).verified());
    }

    @ParameterizedTest
    @CsvSource({"en, " + ENGLISH, "pl, " + POLISH})
    @SneakyThrows
    void refusesMissingSelectedGuidelines(String language, String file, @TempDir Path root) {
        initialized(root, "guidelines: [" + language + "]\n");
        Files.delete(root.resolve(file));
        assertRejected(root, file);
    }

    @ParameterizedTest
    @CsvSource({"en, " + ENGLISH, "pl, " + POLISH})
    @SneakyThrows
    void refusesModifiedSelectedGuidelines(String language, String file, @TempDir Path root) {
        initialized(root, "guidelines: [" + language + "]\n");
        Files.writeString(root.resolve(file), "edited\n");
        assertRejected(root, file);
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    @SneakyThrows
    void requiresEachGuidelineWhenBothAreSelected(String file, @TempDir Path root) {
        initialized(root, "guidelines: [en, pl]\n");
        Files.delete(root.resolve(file));
        assertRejected(root, file);
    }

    @ParameterizedTest
    @CsvSource({"en, " + POLISH, "pl, " + ENGLISH})
    @SneakyThrows
    void refusesExcludedGuidelinesWithoutRemovingThem(String language, String file, @TempDir Path root) {
        initialized(root, "guidelines: [" + language + "]\n");
        Files.writeString(root.resolve(file), "edited\n");
        assertRejected(root, file);
        assertEquals("edited\n", Files.readString(root.resolve(file)));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    @SneakyThrows
    void refusesSymbolicLinksAtEitherGuideline(String file, @TempDir Path root) {
        initialized(root, "guidelines: [en, pl]\n");
        Files.delete(root.resolve(file));
        Files.createSymbolicLink(root.resolve(file), root.resolve("absent.adoc"));
        assertThrows(FailedRunException.class, () -> new ControlledFiles(root).verified());
        assertTrue(Files.isSymbolicLink(root.resolve(file)));
    }

    private static void assertRejected(Path root, String file) {
        FailedRunException failure = assertThrows(FailedRunException.class, () -> new ControlledFiles(root).verified());
        assertTrue(String.valueOf(failure.getMessage()).contains(file));
        assertTrue(String.valueOf(failure.getMessage()).contains("adocent init"));
    }

    @SneakyThrows
    private static void initialized(Path root, String selection) {
        Path file = root.resolve(ConfigurationFile.PATH);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "version: " + new JarVersion().reported() + "\n" + selection);
        new Initialization(root, IsolatedAccount.configured()).performed();
    }
}
