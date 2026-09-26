package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipException;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The file manager a custom rule is compiled through, asked directly. Its classpath is one file that
 * is no archive at all, so any listing that reaches the classpath fails, which shows which listings
 * are answered without reaching it and that the failure reaches the compilation unwrapped.
 */
class ApiOnlyFilesTest {

    private static final Set<JavaFileObject.Kind> CLASSES = Set.of(JavaFileObject.Kind.CLASS);

    @Test
    @SneakyThrows
    void listsNothingForAnInternalAdocentPackage(@TempDir Path workspace) {
        try (
            StandardJavaFileManager standard = standard(workspace);
            JavaFileManager reading = new ApiOnlyFiles(standard).reading()
        ) {
            assertEquals(
                List.of(), reading.list(StandardLocation.CLASS_PATH, "eu.ciechanowiec.adocent.facts", CLASSES, false)
            );
        }
    }

    @Test
    @SneakyThrows
    void passesTheApiPackageToTheDelegateAndRethrowsItsOwnException(@TempDir Path workspace) {
        try (
            StandardJavaFileManager standard = standard(workspace);
            JavaFileManager reading = new ApiOnlyFiles(standard).reading()
        ) {
            assertThrows(
                ZipException.class,
                () -> reading.list(StandardLocation.CLASS_PATH, "eu.ciechanowiec.adocent.api", CLASSES, false)
            );
        }
    }

    @SneakyThrows
    private static StandardJavaFileManager standard(Path workspace) {
        Path unreadable = Files.writeString(workspace.resolve("adocent.jar"), "not an archive");
        StandardJavaFileManager standard = ToolProvider.getSystemJavaCompiler()
            .getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8);
        standard.setLocationFromPaths(StandardLocation.CLASS_PATH, List.of(unreadable));
        return standard;
    }
}
