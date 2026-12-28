package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NamedDocumentsTest {

    private static final String README = "README.adoc";

    private static final String EVERY_README = "**/README.adoc";

    private static final String NESTED = "module/README.adoc";

    @TempDir
    private Path root;

    @BeforeEach
    void preparesARepository() {
        this.git("init", "--quiet");
        this.written(README);
        this.written(NESTED);
        this.written("module/docs/manual.adoc");
    }

    @Test
    void findsEveryFileOfOneName() {
        assertEquals(List.of(README, NESTED), this.paths(EVERY_README));
    }

    @Test
    void findsTrackedFilesAsWellAsNewOnes() {
        this.git("add", README);
        assertEquals(Set.of(README, NESTED), Set.copyOf(this.paths(EVERY_README)));
    }

    @Test
    @SneakyThrows
    void leavesOutIgnoredAndDeletedFiles() {
        this.written("target/README.adoc");
        this.written("removed/README.adoc");
        Files.writeString(this.root.resolve(".gitignore"), "target/\n");
        this.git("add", "removed/README.adoc");
        Files.delete(this.root.resolve("removed/README.adoc"));
        assertEquals(List.of(README, NESTED), this.paths(EVERY_README));
    }

    @Test
    @SneakyThrows
    void leavesOutASymbolicLinkToADocument() {
        Files.createSymbolicLink(this.root.resolve("module/docs/README.adoc"), this.root.resolve(README));
        assertEquals(List.of(README, NESTED), this.paths(EVERY_README));
    }

    /*
     * The repository's own configuration names both the ignore file and the program, which Git would start to
     * learn what changed.
     */
    @Test
    @SneakyThrows
    void readsNoIgnoreFileAndStartsNoProgramTheConfigurationNames(@TempDir Path elsewhere) {
        Path ignored = Files.writeString(elsewhere.resolve("ignored"), "module/\n");
        Path started = elsewhere.resolve("started");
        Path program = Files.writeString(elsewhere.resolve("program"), "#!/bin/sh%ntouch '%s'%n".formatted(started));
        assertTrue(program.toFile().setExecutable(true));
        this.git("config", "core.excludesFile", ignored.toString());
        this.git("config", "core.fsmonitor", program.toString());
        assertEquals(List.of(README, NESTED), this.paths(EVERY_README));
        assertFalse(Files.exists(started));
    }

    @Test
    void keepsAStarWithinOneDirectory() {
        assertEquals(List.of("module/docs/manual.adoc"), this.paths("module/*/*.adoc"));
        assertEquals(List.of(README), this.paths("*.adoc"));
    }

    @Test
    void readsPatternsRelativeToTheDirectory() {
        assertEquals(List.of(README), new NamedDocuments(this.root.resolve("module"), List.of(EVERY_README)).paths());
    }

    @Test
    void givesEachDocumentOnce() {
        assertEquals(List.of(NESTED, README), this.paths(NESTED, EVERY_README, README));
    }

    @Test
    void keepsAPathOfAMissingDocumentAndDropsAPatternWithoutAMatch() {
        assertEquals(List.of("absent.adoc"), this.paths("absent.adoc", "**/absent.adoc"));
    }

    @Test
    void failsOutsideARepository(@TempDir Path elsewhere) {
        NamedDocuments documents = new NamedDocuments(elsewhere, List.of(EVERY_README));
        assertThrows(IllegalStateException.class, documents::paths);
    }

    @Test
    void failsInADirectoryThatDoesNotExist() {
        NamedDocuments documents = new NamedDocuments(this.root.resolve("absent"), List.of(EVERY_README));
        assertThrows(UncheckedIOException.class, documents::paths);
    }

    private List<String> paths(String... names) {
        return new NamedDocuments(this.root, List.of(names)).paths();
    }

    @SneakyThrows
    private void written(String path) {
        Path file = this.root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "= Title\n");
    }

    @SneakyThrows
    private void git(String... arguments) {
        List<String> command = Stream.concat(Stream.of("git"), Stream.of(arguments)).toList();
        assertEquals(0, new ProcessBuilder(command).directory(this.root.toFile()).inheritIO().start().waitFor());
    }
}
