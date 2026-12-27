package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommittedChangesTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String GIT_DIRECTORY = ".git";

    private static final String CHAPTER = "chapter.adoc";

    private static final String COMMITTED = "first\nsecond\nthird\n";

    private static final GitProgram GIT = IsolatedAccount.configured().git();

    @Test
    void findsNothingInAFileMatchingTheLastCommit(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        assertEquals(List.of(), changes(root, DOCUMENT));
    }

    @Test
    void showsAChangedLineAsItWasAndAsItIs(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "first\nSECOND\nthird\n");
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 2, 1, 1, List.of("second"), List.of("SECOND"))),
            changes(root, DOCUMENT)
        );
    }

    @Test
    void comparesAFileOfAProjectBelowTheTopOfTheRepository(@TempDir Path root) {
        committed(root, "docs/" + DOCUMENT, COMMITTED);
        written(root, "docs/" + DOCUMENT, "first\nSECOND\nthird\n");
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 2, 1, 1, List.of("second"), List.of("SECOND"))),
            changes(root.resolve("docs"), DOCUMENT)
        );
    }

    @Test
    void showsAddedLinesWithNothingTheyWere(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "first\nnew one\nnew two\nsecond\nthird\n");
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 2, 2, 0, List.of(), List.of("new one", "new two"))),
            changes(root, DOCUMENT)
        );
    }

    @Test
    void placesDeletedLinesAfterTheLineTheyFollow(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "first\nthird\n");
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 1, 0, 1, List.of("second"), List.of())), changes(root, DOCUMENT)
        );
    }

    @Test
    void placesLinesDeletedAtEitherEndOfTheFileAtThatEnd(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "second\n");
        assertEquals(
            List.of(
                new SourceChange(DOCUMENT, 0, 0, 1, List.of("first"), List.of()),
                new SourceChange(DOCUMENT, 1, 0, 1, List.of("third"), List.of())
            ), changes(root, DOCUMENT)
        );
    }

    @Test
    void keepsEveryRunOfAFileInTheOrderItStands(@TempDir Path root) {
        committed(root, DOCUMENT, "a\nb\nc\nd\ne\nf\n");
        written(root, DOCUMENT, "A\nb\nc\nd\nf\n");
        assertEquals(
            List.of(
                new SourceChange(DOCUMENT, 1, 1, 1, List.of("a"), List.of("A")),
                new SourceChange(DOCUMENT, 4, 0, 1, List.of("e"), List.of())
            ), changes(root, DOCUMENT)
        );
    }

    @Test
    void takesAFileGitDoesNotTrackAsWhollyAdded(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, CHAPTER, "one\ntwo\n");
        assertEquals(
            List.of(new SourceChange(CHAPTER, 1, 2, 0, List.of(), List.of("one", "two"))),
            changes(root, CHAPTER)
        );
    }

    @Test
    void takesEveryFileAsWhollyAddedBeforeTheFirstCommit(@TempDir Path root) {
        IsolatedAccount.repositoryAt(root);
        written(root, DOCUMENT, COMMITTED);
        GIT.required(root, "Staging failed", List.of("add", DOCUMENT));
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 1, 3, 0, List.of(), List.of("first", "second", "third"))),
            changes(root, DOCUMENT)
        );
    }

    @Test
    void readsAPathLiterallyRatherThanAsAPattern(@TempDir Path root) {
        String included = "parts/[draft] *.adoc";
        committed(root, included, COMMITTED);
        written(root, "parts/d *.adoc", COMMITTED);
        written(root, included, "first\nsecond\n");
        assertEquals(
            List.of(new SourceChange(included, 2, 0, 1, List.of("third"), List.of())), changes(root, included)
        );
    }

    @Test
    void comparesEachFileOnceInTheOrderGiven(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, CHAPTER, "one\n");
        written(root, DOCUMENT, "first\nsecond\n");
        List<SourceChange> found = new CommittedChanges(root, GIT).of(
            List.of(CHAPTER, DOCUMENT, CHAPTER)
        );
        assertEquals(List.of(CHAPTER, DOCUMENT), found.stream().map(SourceChange::path).toList());
    }

    @Test
    void keepsTheLinesOfALargeRunUpToTheLimitAndCountsThemAll(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        int added = SourceChange.KEPT + 5;
        String lines = IntStream.rangeClosed(1, added).mapToObj("line %d\n"::formatted).collect(Collectors.joining());
        written(root, DOCUMENT, COMMITTED + lines);
        SourceChange change = changes(root, DOCUMENT).getFirst();
        assertEquals(List.of(4, added, SourceChange.KEPT), List.of(change.line(), change.count(), change.now().size()));
    }

    @Test
    void leavesAFileGitCannotCompareWithoutChanges(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        assertEquals(List.of(), changes(root, "missing.adoc"));
    }

    /*
     * Neither a program that does not exist nor one that fails to compare stops the preview.
     */
    @SneakyThrows
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void leavesEveryFileWithoutChangesWhenGitDoesNotAnswer(boolean present, @TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "changed\n");
        Path program = root.resolve("git");
        if (present) {
            Files.writeString(program, "#!/bin/sh\n[ \"$3\" = cat-file ] || exit 2\n");
            Files.setPosixFilePermissions(program, PosixFilePermissions.fromString("rwx------"));
        }
        GitProgram silent = new GitProgram(program.toString(), Map.of());
        assertEquals(List.of(), new CommittedChanges(root, silent).of(List.of(DOCUMENT)));
    }

    @Test
    void countsNoLineThatDiffersInItsLineBreakAlone(@TempDir Path root) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, DOCUMENT, "first\r\nSECOND\r\nthird\r\n");
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 2, 1, 1, List.of("second"), List.of("SECOND"))),
            changes(root, DOCUMENT)
        );
    }

    /*
     * A comparison inside the repository starts the planted filter, which is what makes the silence of the
     * other one mean anything.
     */
    @SneakyThrows
    @Test
    void startsNoProgramTheRepositoryNames(@TempDir Path root, @TempDir Path outside) {
        committed(root, DOCUMENT, COMMITTED);
        written(root, ".gitattributes", "*.adoc filter=planted\n");
        Path started = outside.resolve("started");
        GIT.required(
            root, "Planting the filter failed",
            List.of("config", "filter.planted.clean", "touch '%s' && cat".formatted(started))
        );
        written(root, DOCUMENT, "first\nthird\n");
        GIT.required(root, "Comparing failed", List.of("diff", "HEAD"));
        assertTrue(Files.deleteIfExists(started));
        GitProgram bound = new GitProgram(
            Stream.concat(
                GIT.environment().entrySet().stream(),
                Stream.of(Map.entry("GIT_DIR", root.resolve(GIT_DIRECTORY).toString()))
            ).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))
        );
        assertEquals(
            List.of(1, 1),
            Stream.of(GIT, bound).map(git -> new CommittedChanges(root, git).of(List.of(DOCUMENT)).size()).toList()
        );
        assertFalse(Files.exists(started));
    }

    @Test
    void readsACountLeftOutAsOneAndSkipsTheNoteOnALastLineBreak() {
        String diff = """
            diff --git a/README.adoc b/README.adoc
            --- a/README.adoc
            +++ b/README.adoc
            @@ -3 +3 @@ heading
            -old
            \\ No newline at end of file
            +new
            \\ No newline at end of file
            """;
        assertEquals(
            List.of(new SourceChange(DOCUMENT, 3, 1, 1, List.of("old"), List.of("new"))),
            CommittedChanges.hunks(DOCUMENT, diff)
        );
    }

    private static List<SourceChange> changes(Path root, String path) {
        return new CommittedChanges(root, GIT).of(List.of(path));
    }

    private static void committed(Path root, String path, String text) {
        if (!Files.isDirectory(root.resolve(GIT_DIRECTORY))) {
            IsolatedAccount.repositoryAt(root);
        }
        written(root, path, text);
        GIT.required(root, "Staging failed", List.of("--literal-pathspecs", "add", "--", path));
        GIT.required(root, "Committing failed", List.of("commit", "--quiet", "--message", "Commit the source"));
    }

    @SneakyThrows
    private static void written(Path root, String path, String text) {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
