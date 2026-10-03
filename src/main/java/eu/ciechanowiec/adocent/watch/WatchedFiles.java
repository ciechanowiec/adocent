package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.FileDigest;
import eu.ciechanowiec.adocent.preview.FileStates;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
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
 * <p>A file is read for its bytes only when its size, its modification time or its identity moved
 * since the reading before, so a preview of a document with large images doesn't digest every image
 * four times a second. A write that leaves the bytes as they were still leaves the state as it was,
 * because the state is the digest of the bytes.
 */
final class WatchedFiles {

    private final Path root;

    private final List<String> fixed;

    private final AtomicReference<List<String>> referenced;

    private final AtomicReference<Map<String, Probe>> probes;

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
        this.probes = new AtomicReference<>(Map.of());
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
    FileStates current() {
        Map<String, Probe> before = Objects.requireNonNull(this.probes.get());
        Map<String, Probe> now = Stream.concat(
            this.fixed.stream(), Objects.requireNonNull(this.referenced.get()).stream()
        )
            .distinct()
            .collect(
                Collectors.toMap(
                    Function.identity(), path -> this.probed(path, before), (first, _) -> first, TreeMap::new
                )
            );
        this.probes.set(Map.copyOf(now));
        return FileStates.of(
            now.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().state()))
        );
    }

    private Probe probed(String path, Map<String, Probe> before) {
        Path file = this.root.resolve(path);
        Optional<Probe> outline = outlined(file);
        return outline
            .map(
                drawn -> Optional.ofNullable(before.get(path))
                    .filter(drawn::sameOutline)
                    .orElseGet(() -> drawn.withState(new FileDigest(file).value()))
            )
            .orElseGet(Probe::absent);
    }

    private static Optional<Probe> outlined(Path file) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(
                file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS
            );
            return Optional.of(attributes)
                .filter(BasicFileAttributes::isRegularFile)
                .map(
                    regular -> new Probe(
                        regular.size(), regular.lastModifiedTime(), String.valueOf(regular.fileKey()), FileDigest.ABSENT
                    )
                );
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    /*
     * What a file looked like from outside the last time it was read, and the state of its bytes then.
     */
    private record Probe(long size, FileTime modified, String identity, String state) {

        private static final long NO_SIZE = -1;

        static Probe absent() {
            return new Probe(NO_SIZE, FileTime.fromMillis(0), FileDigest.ABSENT, FileDigest.ABSENT);
        }

        boolean sameOutline(Probe other) {
            return this.size() == other.size() && this.modified().equals(other.modified())
                && this.identity().equals(other.identity());
        }

        Probe withState(String read) {
            return new Probe(this.size(), this.modified(), this.identity(), read);
        }
    }
}
