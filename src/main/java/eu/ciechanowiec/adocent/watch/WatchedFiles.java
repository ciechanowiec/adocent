package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.preview.FileDigests;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The files whose change starts an update, read on the host.
 *
 * <p>Three of them are known from the start: the document and the two files of the project that
 * decide how it is rendered and linted. The rest are whatever the latest rendering read, which the
 * rendering names, so a file the document starts to include is watched from the rendering that first
 * read it.
 *
 * <p>The commit the repository is on is watched as well, because the preview marks what differs from
 * it, and a commit changes that without changing any file of the document. Git names the commit in
 * the {@code HEAD} file of the Git directory, or names the branch there and the commit in the file of
 * the branch in the common directory, so both files are read. In an ordinary clone both lie in the
 * {@code .git} directory of the root. A linked worktree and a submodule keep them outside the
 * repository, where they are named by their absolute paths, and the other side, which reads only the
 * repository, is never asked about them.
 *
 * <p>The state of a file is the digest of its bytes, because a program can change a file while
 * preserving its size, modification time and identity. A write that leaves the bytes as they were
 * still leaves the state as it was. The files are read four times a second, so a digest is kept and
 * the bytes are read again only once the file may hold others, which {@link RecordedDigests} decides
 * from what no program can put back.
 */
final class WatchedFiles {

    private static final String HEAD = "HEAD";

    /*
     * A branch named in the HEAD file, restricted to the characters of a plain branch path, so the
     * file read for it stays inside the common directory.
     */
    private static final Pattern BRANCH = Pattern.compile("^ref: (refs/heads/[A-Za-z0-9._/-]+)\\s*$");

    private static final String UP = "..";

    private final Path root;

    private final GitDirectories git;

    private final List<String> fixed;

    private final AtomicReference<List<String>> referenced;

    private final RecordedDigests digests;

    /**
     * Watches the document and the files that decide how it is rendered and linted.
     *
     * @param root     the project repository root
     * @param document the document, relative to the root
     * @param git      where Git keeps the data of the repository
     */
    WatchedFiles(Path root, String document, GitDirectories git) {
        this.root = root;
        this.git = git;
        this.fixed = List.of(
            document,
            Path.of(".adocent", "adocent.yaml").toString(),
            Path.of(".adocent", "vocabulary.txt").toString()
        );
        this.referenced = new AtomicReference<>(List.of());
        this.digests = new RecordedDigests();
    }

    /**
     * Watches every file the latest rendering read, beside the files watched from the start.
     *
     * @param files the files the rendering read, relative to the root
     */
    void referencing(List<String> files) {
        this.referenced.set(List.copyOf(files));
    }

    /**
     * Reads the state of every watched file.
     *
     * @return the states, by path relative to the root, or by absolute path for a file of Git data
     *         kept outside the repository
     */
    FileDigests current() {
        List<String> paths = Stream.of(
            this.fixed.stream(), this.commit(), Objects.requireNonNull(this.referenced.get()).stream()
        ).flatMap(named -> named).distinct().toList();
        this.digests.retained(paths.stream().map(this.root::resolve).toList());
        return FileDigests.of(
            paths.stream().collect(
                Collectors.toMap(Function.identity(), path -> this.digests.of(this.root.resolve(path)))
            )
        );
    }

    /**
     * Gives the states a rendering read the files now watched in.
     *
     * <p>The rendering was asked for with the states of the files watched until then, and what it read
     * may have added files to them. Such a file counts as read in its present state when nothing
     * changed it since the rendering started. A file that did change may have been read before the
     * change or after it, so it is left out, and the next reading then differs from this one and
     * starts another update.
     *
     * @param asked   the states the rendering was asked for with
     * @param started when the rendering started
     * @return the state of every watched file the rendering is known to have read
     */
    FileDigests read(FileDigests asked, Instant started) {
        Map<String, String> before = asked.states();
        Map<String, String> read = new HashMap<>(this.current().states());
        read.keySet().removeIf(
            path -> !before.containsKey(path) && !this.digests.unchangedSince(this.root.resolve(path), started)
        );
        read.replaceAll(before::getOrDefault);
        return FileDigests.of(read);
    }

    /**
     * Keeps the states of the files the other side reads.
     *
     * @param states the states of every watched file
     * @return the states of the files inside the repository
     */
    static FileDigests shared(FileDigests states) {
        Map<String, String> inside = states.states().entrySet().stream()
            .filter(entry -> !Path.of(entry.getKey()).isAbsolute())
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return FileDigests.of(inside);
    }

    private Stream<String> commit() {
        Path head = this.git.git().resolve(HEAD);
        return Stream.concat(Stream.of(head), this.branch(head).stream()).map(this::keyOf);
    }

    private Optional<Path> branch(Path head) {
        return Optional.of(head)
            .filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
            .flatMap(WatchedFiles::named)
            .map(BRANCH::matcher)
            .filter(Matcher::matches)
            .map(named -> named.group(1))
            .filter(branch -> !branch.contains(UP))
            .map(this.git.common()::resolve);
    }

    private String keyOf(Path file) {
        return (file.startsWith(this.root) ? this.root.relativize(file) : file).toString();
    }

    private static Optional<String> named(Path head) {
        try {
            return Optional.of(Files.readString(head));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
