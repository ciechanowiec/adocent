package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.FileStates;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * The files whose change starts an update, read on the host.
 *
 * <p>Three of them are known from the start: the document and the two files of the project that
 * decide how it is rendered and linted. The rest are whatever the latest rendering read, which the
 * rendering names, so a file the document starts to include is watched from the rendering that first
 * read it.
 *
 * <p>Every reading digests the bytes, because a program can change a file while preserving its size,
 * modification time and identity. A write that leaves the bytes as they were still leaves the state
 * as it was, because the state is the digest of the bytes.
 */
final class WatchedFiles {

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
    FileStates current() {
        return FileStates.read(
            this.root,
            Stream.concat(this.fixed.stream(), Objects.requireNonNull(this.referenced.get()).stream()).toList()
        );
    }
}
