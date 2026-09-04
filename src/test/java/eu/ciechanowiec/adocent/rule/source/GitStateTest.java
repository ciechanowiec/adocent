package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the repository says about many paths asked about at once.
 *
 * <p>The rules ask about every archived source of a document in one question, and the answer has
 * to be the answer each source would have got alone: a path the repository tracks, a path it
 * tracks whose bytes it has not recorded, a path it does not track, and a path it cannot be asked
 * about. A path with a space and a path that was renamed are asked about as well, because the raw
 * form the answer is read in writes the first as it is and follows the second with the path it was
 * renamed from, which is not a path the question was about.
 */
class GitStateTest {

    private static final String CLEAN = "sources/clean.txt";

    private static final String CHANGED = "sources/changed.txt";

    private static final String SPACED = "sources/with space.txt";

    private static final String ABSENT = "sources/absent.txt";

    private static final String MOVED = "sources/moved.txt";

    private static final String ORIGIN = "sources/origin.txt";

    private static final String WRITTEN = "written\n";

    private static final int MANY = 1200;

    @Test
    void tellsTrackedPathsFromUntrackedOnesInOneQuestion(@TempDir Path root) {
        Path spaced = root.resolve(SPACED);
        GitState git = committed(root, List.of(CLEAN, CHANGED, spaced.toString()));
        written(root.resolve(ABSENT));
        assertEquals(
            Set.of(CLEAN, CHANGED, SPACED),
            git.tracked(List.of(CLEAN, CHANGED, SPACED, ABSENT))
        );
    }

    @Test
    void tellsChangedPathsFromCleanOnesInOneQuestion(@TempDir Path root) {
        GitState git = committed(root, List.of(CLEAN, CHANGED, SPACED));
        written(root.resolve(CHANGED));
        written(root.resolve(SPACED));
        assertEquals(Set.of(CHANGED, SPACED), git.unclean(List.of(CLEAN, CHANGED, SPACED)));
    }

    @Test
    void passesOverThePathARenamedSourceWasRenamedFrom(@TempDir Path root) {
        GitState git = committed(root, List.of(ORIGIN, CLEAN));
        new GitCommand(root).said("mv", "--", ORIGIN, MOVED);
        Set<String> unclean = git.unclean(List.of(MOVED, CLEAN, ORIGIN));
        assertEquals(Set.of(MOVED), unclean);
    }

    @Test
    void asksAboutMorePathsThanOneGroupHoldsWithoutLosingAny(@TempDir Path root) {
        List<String> paths = IntStream.range(0, MANY).mapToObj("sources/%d.txt"::formatted).toList();
        GitState git = committed(root, List.of(paths.getFirst(), paths.getLast()));
        assertEquals(Set.of(paths.getFirst(), paths.getLast()), git.tracked(paths));
    }

    @Test
    void readsEveryPathAsUncleanWhereTheRepositoryCannotAnswer(@TempDir Path root) {
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(CLEAN, CHANGED), git.unclean(List.of(CLEAN, CHANGED)));
        assertTrue(git.tracked(List.of(CLEAN, CHANGED)).isEmpty());
    }

    @SneakyThrows
    private static GitState committed(Path root, List<String> paths) {
        for (String path : paths) {
            written(root.resolve(path));
        }
        new GitCommand(root).said("init", "-q");
        new GitCommand(root).said(Stream.concat(Stream.of("add", "--"), paths.stream()).toArray(String[]::new));
        new GitCommand(root).said("commit", "-q", "-m", "The sources as they stand");
        return new GitState(new ProjectRepository(root));
    }

    @SneakyThrows
    private static void written(Path file) {
        Files.createDirectories(file.getParent());
        Files.writeString(file, WRITTEN, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
