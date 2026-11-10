package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * its {@code HEAD} file, or names the branch there and the commit in the file of the branch, so both
 * files are read. A repository keeping its Git data elsewhere, such as a linked worktree, has neither
 * file in place, and its marks follow the next change of a watched file instead.
 *
 * <p>Every reading digests the bytes, because a program can change a file while preserving its size,
 * modification time and identity. A write that leaves the bytes as they were still leaves the state
 * as it was, because the state is the digest of the bytes.
 */
final class WatchedFiles {

    private static final Path HEAD = Path.of(".git", "HEAD");

    /*
     * A branch named in the HEAD file, restricted to the characters of a plain branch path, so the
     * file read for it stays inside the Git directory.
     */
    private static final Pattern BRANCH = Pattern.compile("^ref: (refs/heads/[A-Za-z0-9._/-]+)\\s*$");

    private static final String UP = "..";

    private final Path root;

    private final List<String> fixed;

    private final AtomicReference<List<String>> referenced;

    /**
     * Watches the document and the files that decide how it is rendered and linted.
     *
     * @param root     the project repository root
     * @param document the document, relative to the root
     */
    WatchedFiles(Path root, String document) {
        this.root = root;
        this.fixed = List.of(
            document,
            Path.of(".adocent", "adocent.yaml").toString(),
            Path.of(".adocent", "vocabulary.txt").toString()
        );
        this.referenced = new AtomicReference<>(List.of());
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
     * @return the states, by path relative to the root
     */
    FileDigests current() {
        return FileDigests.read(
            this.root,
            Stream.of(this.fixed.stream(), this.commit(), Objects.requireNonNull(this.referenced.get()).stream())
                .flatMap(paths -> paths)
                .toList()
        );
    }

    private Stream<String> commit() {
        return Stream.concat(Stream.of(HEAD.toString()), this.branch().stream());
    }

    private Optional<String> branch() {
        return Optional.of(this.root.resolve(HEAD))
            .filter(head -> Files.isRegularFile(head, LinkOption.NOFOLLOW_LINKS))
            .flatMap(WatchedFiles::named)
            .map(BRANCH::matcher)
            .filter(Matcher::matches)
            .map(named -> named.group(1))
            .filter(branch -> !branch.contains(UP))
            .map(branch -> HEAD.resolveSibling(branch).toString());
    }

    private static Optional<String> named(Path head) {
        try {
            return Optional.of(Files.readString(head));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
