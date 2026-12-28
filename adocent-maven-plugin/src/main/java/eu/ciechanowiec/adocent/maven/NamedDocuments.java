package eu.ciechanowiec.adocent.maven;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The documents a build names, each by its path or by a pattern.
 *
 * <p>A pattern stands for the files Git finds, so a build directory or an installed package that the
 * repository ignores adds no document. As in every reading adocent makes of a repository, the ignore file
 * of the account has no say, no program the repository names is started, and nothing is fetched.
 *
 * @param directory the directory the paths and patterns are relative to
 * @param names     the paths and patterns
 */
record NamedDocuments(Path directory, List<String> names) {

    private static final List<String> SEARCH = List.of(
        "git", "-c", "core.excludesFile=/dev/null", "-c", "core.fsmonitor=false", "-c", "safe.bareRepository=explicit",
        "ls-files", "-z", "--cached", "--others", "--exclude-standard", "--"
    );

    /*
     * Git sets these for a hook, and a build started by one would search the repository they name as if this
     * directory were its top.
     */
    private static final Set<String> HOOK = Set.of("GIT_DIR", "GIT_WORK_TREE", "GIT_INDEX_FILE");

    /*
     * A partial clone fetches the objects it lacks. A Git older than the first variable ignores it, so the second
     * allows only a transport no repository can name.
     */
    private static final Map<String, String> OFFLINE = Map.of(
        "GIT_NO_LAZY_FETCH", "1", "GIT_ALLOW_PROTOCOL", "none-" + UUID.randomUUID()
    );

    NamedDocuments {
        names = List.copyOf(names);
    }

    /**
     * Gives the path of each document once.
     *
     * <p>A path is given as it is named, whether or not a file is there, so that a missing document is
     * reported. A pattern may match nothing.
     *
     * @return the paths, relative to the directory
     */
    List<String> paths() {
        return this.names().stream().flatMap(name -> pattern(name) ? this.matching(name) : Stream.of(name))
            .distinct().toList();
    }

    private static boolean pattern(String name) {
        return name.contains("*") || name.contains("?");
    }

    /*
     * Git also lists a file that was deleted without being committed, a submodule, and a symbolic link, which
     * adocent reads no document through.
     */
    private Stream<String> matching(String pattern) {
        try {
            return this.listed(pattern).filter(
                path -> Files.isRegularFile(this.directory().resolve(path), LinkOption.NOFOLLOW_LINKS)
            );
        } catch (IOException exception) {
            throw new UncheckedIOException("Git could not be started", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The search for documents was interrupted", exception);
        }
    }

    private Stream<String> listed(String pattern) throws IOException, InterruptedException {
        ProcessBuilder git = new ProcessBuilder(Stream.concat(SEARCH.stream(), Stream.of(":(glob)" + pattern)).toList())
            .directory(this.directory().toFile()).redirectError(ProcessBuilder.Redirect.INHERIT);
        git.environment().keySet().removeAll(HOOK);
        git.environment().putAll(OFFLINE);
        Process process = git.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (process.waitFor() != 0) {
            throw new IllegalStateException("Git could not search %s for %s".formatted(this.directory(), pattern));
        }
        return output.isEmpty() ? Stream.empty() : Stream.of(output.split("\0"));
    }
}
